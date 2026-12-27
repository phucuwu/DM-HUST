package vn.edu.hust.dmhust.modules.accommodation.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.accommodation.support.AccommodationWebIT;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** S2-F14 T020: S-3 and S-4 over HTTP (http-api.md v1). */
class MeCancellationRequestApiIT extends AccommodationWebIT {

  private Session student;
  private UUID assignment;

  @BeforeEach
  void setUp() throws Exception {
    student = students.approved("acc-req");
    assignment = fixtures.allocated(student.accountId());
  }

  @Test
  @Tag("AC-S2-F14-004-01")
  void submitReturnsTheOwnCancellationRequestShape() throws Exception {
    Response response = submit(assignment, student, Map.of("reason", "Family moved"));

    assertThat(response.status()).isEqualTo(201);
    JsonNode data = response.data();
    assertThat(fieldNames(data))
        .containsExactlyInAnyOrder(
            "id",
            "assignmentId",
            "status",
            "reason",
            "submittedAt",
            "withdrawnAt",
            "decidedAt",
            "decisionReason");
    assertThat(data.get("assignmentId").asText()).isEqualTo(assignment.toString());
    assertThat(data.get("status").asText()).isEqualTo("PENDING");
    assertThat(data.get("reason").asText()).isEqualTo("Family moved");
    assertThat(data.get("submittedAt").asText()).isEqualTo("2027-01-10T05:00:00Z");
    assertThat(data.get("withdrawnAt").isNull()).isTrue();
    assertThat(data.get("decidedAt").isNull()).isTrue();
    assertThat(data.get("decisionReason").isNull()).isTrue();
  }

  @Test
  @Tag("AC-S2-F14-004-01")
  void invalidBodiesAre400() throws Exception {
    String emoji = "😀";
    for (Object body :
        List.<Object>of(Map.of(), Map.of("reason", "  "), Map.of("reason", emoji.repeat(1001)))) {
      Response response = submit(assignment, student, body);
      assertThat(response.status()).as(body.toString()).isEqualTo(400);
      assertThat(response.errorCode()).isEqualTo("VALIDATION_FAILED");
      assertThat(response.error().get("details").get(0).get("field").asText()).isEqualTo("reason");
    }
    Response unknown = submit(assignment, student, Map.of("reason", "x", "extra", 1));
    assertThat(unknown.status()).isEqualTo(400);
    assertThat(unknown.error().get("details").get(0).get("code").asText())
        .isEqualTo("UNKNOWN_FIELD");
    Response malformed =
        call(
            HttpMethod.POST,
            "/api/me/room-assignments/not-a-uuid/cancellation-requests",
            student,
            Map.of("reason", "x"));
    assertThat(malformed.status()).isEqualTo(400);
    assertThat(fixtures.requests(assignment)).isZero();

    assertThat(submit(assignment, student, Map.of("reason", emoji.repeat(1000))).status())
        .isEqualTo(201);
  }

  @Test
  @Tag("AC-S2-F14-004-01")
  @Tag("AC-S2-F14-004-02")
  void conflictsCarryTheirCodes() throws Exception {
    assertThat(submit(assignment, student, Map.of("reason", "first")).status()).isEqualTo(201);
    Response pending = submit(assignment, student, Map.of("reason", "second"));
    assertThat(pending.status()).isEqualTo(409);
    assertThat(pending.errorCode()).isEqualTo("CANCELLATION_REQUEST_PENDING");

    UUID checkedIn =
        fixtures.assignment(
            fixtures.room(),
            student.accountId(),
            "CHECKED_IN",
            LocalDate.of(2026, 9, 1),
            LocalDate.of(2027, 1, 9));
    Response late = submit(checkedIn, student, Map.of("reason", "late"));
    assertThat(late.status()).isEqualTo(409);
    assertThat(late.errorCode()).isEqualTo("ASSIGNMENT_STATE_CONFLICT");
  }

  @Test
  @Tag("AC-S2-F14-004-02")
  @Tag("BR-AUTH-04")
  void anotherStudentsRecordsAre404LikeMissingOnes() throws Exception {
    Session other = students.approved("acc-req-other");
    UUID theirs = fixtures.allocated(other.accountId());
    Response submitted = submit(theirs, other, Map.of("reason", "theirs"));
    UUID theirRequest = UUID.fromString(submitted.data().get("id").asText());

    Response foreignAssignment = submit(theirs, student, Map.of("reason", "x"));
    Response missingAssignment = submit(UUID.randomUUID(), student, Map.of("reason", "x"));
    Response foreignRequest = withdraw(theirRequest, student);
    Response missingRequest = withdraw(UUID.randomUUID(), student);

    for (Response r :
        List.of(foreignAssignment, missingAssignment, foreignRequest, missingRequest)) {
      assertThat(r.status()).isEqualTo(404);
      assertThat(r.body()).isEqualTo(missingAssignment.body());
    }
    assertThat(fixtures.requests(theirs)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F14-004-03")
  void withdrawThenWithdrawAgain() throws Exception {
    Response submitted = submit(assignment, student, Map.of("reason", "x"));
    UUID request = UUID.fromString(submitted.data().get("id").asText());

    Response withdrawn = withdraw(request, student);
    assertThat(withdrawn.status()).isEqualTo(200);
    assertThat(withdrawn.data().get("status").asText()).isEqualTo("WITHDRAWN");
    assertThat(withdrawn.data().get("withdrawnAt").asText()).isEqualTo("2027-01-10T05:00:00Z");

    Response again = withdraw(request, student);
    assertThat(again.status()).isEqualTo(409);
    assertThat(again.errorCode()).isEqualTo("CANCELLATION_REQUEST_STATE_CONFLICT");
  }

  /** The 401/403/CSRF part of AC 009-01 stays blocked (OPEN-04), so no AC tag here. */
  @Test
  void refusalsBeforeAnyWrite() throws Exception {
    Map<String, String> body = Map.of("reason", "x");
    Response anonymous = submit(assignment, null, body);
    assertThat(anonymous.status()).isEqualTo(401);
    assertThat(anonymous.errorCode()).isEqualTo("AUTH_REQUIRED");

    for (RoleCode role : List.of(RoleCode.ACCOMMODATION_STAFF, RoleCode.SYSTEM_ADMINISTRATOR)) {
      Response staff = submit(assignment, students.staff(role), body);
      assertThat(staff.status()).as(role.name()).isEqualTo(403);
      assertThat(staff.errorCode()).isEqualTo("FORBIDDEN");
    }

    Response noCsrf =
        callWithoutCsrf(
            HttpMethod.POST,
            "/api/me/room-assignments/" + assignment + "/cancellation-requests",
            student);
    assertThat(noCsrf.status()).isEqualTo(403);
    assertThat(noCsrf.errorCode()).isEqualTo("CSRF_INVALID");

    Session pending = students.pending("acc-req-pending");
    UUID pendingAssignment = fixtures.allocated(pending.accountId());
    Response notApproved = submit(pendingAssignment, pending, body);
    assertThat(notApproved.status()).isEqualTo(403);
    assertThat(notApproved.errorCode()).isEqualTo("PROFILE_NOT_APPROVED");

    assertThat(fixtures.requests(assignment)).isZero();
    assertThat(fixtures.requests(pendingAssignment)).isZero();
  }

  @Test
  void orderOfChecks() throws Exception {
    Map<String, String> blank = Map.of("reason", " ");
    assertThat(submit(assignment, null, blank).status()).isEqualTo(401);
    assertThat(submit(assignment, students.staff(RoleCode.ACCOMMODATION_STAFF), blank).status())
        .isEqualTo(403);

    UUID theirs = fixtures.allocated(students.approved("acc-req-order").accountId());
    assertThat(submit(theirs, student, blank).status()).isEqualTo(400);

    UUID checkedIn =
        fixtures.assignment(
            fixtures.room(),
            student.accountId(),
            "CHECKED_IN",
            LocalDate.of(2026, 9, 1),
            LocalDate.of(2027, 1, 9));
    assertThat(submit(checkedIn, student, blank).status()).isEqualTo(400);
  }

  private Response submit(UUID assignmentId, Session session, Object body) throws Exception {
    return call(
        HttpMethod.POST,
        "/api/me/room-assignments/" + assignmentId + "/cancellation-requests",
        session,
        body);
  }

  private Response withdraw(UUID requestId, Session session) throws Exception {
    return call(
        HttpMethod.POST, "/api/me/cancellation-requests/" + requestId + "/withdraw", session, null);
  }

  private static List<String> fieldNames(JsonNode node) {
    return node.propertyNames().stream().toList();
  }
}
