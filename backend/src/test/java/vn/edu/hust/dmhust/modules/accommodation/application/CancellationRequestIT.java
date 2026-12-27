package vn.edu.hust.dmhust.modules.accommodation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.accommodation.application.cancellationrequest.ManageCancellationRequestHandler;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.CancellationRequestRow;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequestStatus;
import vn.edu.hust.dmhust.modules.accommodation.support.AccommodationIT;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ErrorKind;

/**
 * S2-F14 T017: a student's own cancellation requests through the handler, on a real PostgreSQL.
 *
 * <p>Reading of AC-S2-F14-009-03 (analysis M4): a refused write is a business-rule refusal (409) of
 * an authenticated student's valid request on an existing own record. 400, 401, 403 and 404 write
 * no audit row, as {@code ManageRoomTypeHandler} does, so no other student's record id enters the
 * audit trail.
 */
class CancellationRequestIT extends AccommodationIT {

  private static final String SUBMITTED = AccommodationAudit.CANCELLATION_REQUEST_SUBMITTED;
  private static final String WITHDRAWN = AccommodationAudit.CANCELLATION_REQUEST_WITHDRAWN;

  @Autowired private ManageCancellationRequestHandler handler;
  @Autowired private ObjectMapper json;

  private UUID student;
  private UUID assignment;

  @BeforeEach
  void setUp() {
    student = fixtures.student();
    assignment = fixtures.allocated(student);
  }

  @Test
  @Tag("AC-S2-F14-004-01")
  @Tag("AC-S2-F14-009-03")
  void submitOnOwnAllocatedCreatesOnePendingRequestAndLeavesTheAssignment() {
    Map<String, Object> before = fixtures.assignmentRow(assignment);

    CancellationRequestRow request = submit(assignment, " family moved ");

    assertThat(request.status()).isEqualTo(CancellationRequestStatus.PENDING);
    assertThat(request.reason()).isEqualTo("family moved");
    assertThat(request.submittedAt()).isEqualTo(NOW);
    assertThat(request.withdrawnAt()).isNull();
    assertThat(fixtures.requests(assignment)).isEqualTo(1);
    assertThat(fixtures.assignmentRow(assignment)).isEqualTo(before);

    List<Map<String, Object>> rows = fixtures.auditRows(SUBMITTED, request.id(), "SUCCESS");
    assertThat(rows).hasSize(1);
    Map<String, Object> row = rows.getFirst();
    assertThat(row.get("actor_account_id")).isEqualTo(student);
    assertThat(row.get("target_type")).isEqualTo("CANCELLATION_REQUEST");
    JsonNode values = json.readTree(row.get("new_values").toString());
    assertThat(values.get("assignmentId").asText()).isEqualTo(assignment.toString());
    assertThat(values.get("status").asText()).isEqualTo("PENDING");
    assertThat(values.get("reason").asText()).isEqualTo("family moved");
  }

  @Test
  @Tag("AC-S2-F14-004-01")
  @Tag("AC-S2-F14-009-03")
  void aSecondSubmitWhilePendingIsRefusedAndAudited() {
    submit(assignment, "first");

    assertConflict(() -> submit(assignment, "second"), "CANCELLATION_REQUEST_PENDING");

    assertThat(fixtures.requests(assignment)).isEqualTo(1);
    List<Map<String, Object>> rejected = fixtures.auditRows(SUBMITTED, assignment, "REJECTED");
    assertThat(rejected).hasSize(1);
    assertThat(rejected.getFirst().get("target_type")).isEqualTo("ROOM_ASSIGNMENT");
    assertThat(rejected.getFirst().get("reason")).isEqualTo("CANCELLATION_REQUEST_PENDING");
    assertThat(rejected.getFirst().get("actor_account_id")).isEqualTo(student);
  }

  @Test
  @Tag("AC-S2-F14-004-02")
  @Tag("AC-S2-F14-009-03")
  @Tag("BR-AUTH-04")
  void ownAssignmentsPastAllocationAreRefusedAndAudited() {
    int year = 2023; // one stay per year: a student's reservations never overlap
    for (String status : List.of("CHECKED_IN", "CANCELLED", "CHECKED_OUT")) {
      year++;
      UUID own =
          fixtures.assignment(
              fixtures.room(),
              student,
              status,
              LocalDate.of(year, 1, 5),
              LocalDate.of(year, 6, 30));

      assertConflict(() -> submit(own, "too late"), "ASSIGNMENT_STATE_CONFLICT");

      assertThat(fixtures.requests(own)).as(status).isZero();
      List<Map<String, Object>> rejected = fixtures.auditRows(SUBMITTED, own, "REJECTED");
      assertThat(rejected).as(status).hasSize(1);
      assertThat(rejected.getFirst().get("target_type")).isEqualTo("ROOM_ASSIGNMENT");
      assertThat(rejected.getFirst().get("reason")).isEqualTo("ASSIGNMENT_STATE_CONFLICT");
    }
  }

  @Test
  @Tag("AC-S2-F14-004-02")
  @Tag("BR-AUTH-04")
  void anotherStudentsAssignmentIsNotFoundLikeAMissingOne() {
    UUID other = fixtures.allocated(fixtures.student());
    long auditBefore = fixtures.auditRowsBy(SUBMITTED, student);

    assertNotFound(() -> submit(other, "not mine"));
    assertNotFound(() -> submit(UUID.randomUUID(), "missing"));

    assertThat(fixtures.requests(other)).isZero();
    assertThat(fixtures.auditRowsBy(SUBMITTED, student)).isEqualTo(auditBefore);
  }

  @Test
  @Tag("AC-S2-F14-004-03")
  @Tag("AC-S2-F14-009-03")
  void withdrawOwnPendingKeepsTheRowAndTheAssignment() {
    CancellationRequestRow pending = submit(assignment, "x");
    Map<String, Object> before = fixtures.assignmentRow(assignment);
    clock.advance(java.time.Duration.ofMinutes(5));

    CancellationRequestRow withdrawn = withdraw(pending.id());

    assertThat(withdrawn.status()).isEqualTo(CancellationRequestStatus.WITHDRAWN);
    assertThat(withdrawn.withdrawnAt()).isEqualTo(NOW.plusSeconds(300));
    assertThat(fixtures.requests(assignment)).isEqualTo(1);
    assertThat(fixtures.assignmentRow(assignment)).isEqualTo(before);
    List<Map<String, Object>> rows = fixtures.auditRows(WITHDRAWN, pending.id(), "SUCCESS");
    assertThat(rows).hasSize(1);
    assertThat(json.readTree(rows.getFirst().get("old_values").toString()).get("status").asText())
        .isEqualTo("PENDING");
    assertThat(json.readTree(rows.getFirst().get("new_values").toString()).get("status").asText())
        .isEqualTo("WITHDRAWN");
  }

  @Test
  @Tag("AC-S2-F14-004-03")
  @Tag("AC-S2-F14-009-03")
  void withdrawingTwiceIsRefusedAndAudited() {
    CancellationRequestRow pending = submit(assignment, "x");
    withdraw(pending.id());

    assertConflict(() -> withdraw(pending.id()), "CANCELLATION_REQUEST_STATE_CONFLICT");

    List<Map<String, Object>> rejected = fixtures.auditRows(WITHDRAWN, pending.id(), "REJECTED");
    assertThat(rejected).hasSize(1);
    assertThat(rejected.getFirst().get("target_type")).isEqualTo("CANCELLATION_REQUEST");
  }

  @Test
  @Tag("AC-S2-F14-004-02")
  @Tag("BR-AUTH-04")
  void anotherStudentsRequestCannotBeWithdrawn() {
    UUID owner = fixtures.student();
    UUID theirs = fixtures.allocated(owner);
    CancellationRequestRow request = asStudent(owner, () -> handler.submit(theirs, "their reason"));
    long auditBefore = fixtures.auditRowsBy(WITHDRAWN, student);

    assertNotFound(() -> withdraw(request.id()));
    assertNotFound(() -> withdraw(UUID.randomUUID()));

    assertThat(
            jdbc.queryForObject(
                "SELECT status FROM cancellation_request WHERE id = ?", String.class, request.id()))
        .isEqualTo("PENDING");
    assertThat(fixtures.auditRowsBy(WITHDRAWN, student)).isEqualTo(auditBefore);
  }

  @Test
  @Tag("AC-S2-F14-004-01")
  void aNewRequestIsAcceptedAfterWithdrawal() {
    withdraw(submit(assignment, "first").id());

    submit(assignment, "second");

    assertThat(
            jdbc.queryForList(
                "SELECT status FROM cancellation_request WHERE assignment_id = ? ORDER BY status",
                String.class,
                assignment))
        .containsExactly("PENDING", "WITHDRAWN");
  }

  @Test
  @Tag("AC-S2-F14-004-01")
  void anInvalidReasonIsA400BeforeAnyLookup() {
    UUID other = fixtures.allocated(fixtures.student());
    UUID checkedIn =
        fixtures.assignment(
            fixtures.room(),
            student,
            "CHECKED_IN",
            LocalDate.of(2026, 9, 1),
            LocalDate.of(2027, 1, 9));
    long auditBefore = fixtures.auditRowsBy(SUBMITTED, student);

    assertValidation(() -> submit(other, "  "));
    assertValidation(() -> submit(checkedIn, ""));
    assertValidation(() -> submit(UUID.randomUUID(), null));

    assertThat(fixtures.requests(other)).isZero();
    assertThat(fixtures.requests(checkedIn)).isZero();
    assertThat(fixtures.auditRowsBy(SUBMITTED, student)).isEqualTo(auditBefore);
  }

  /**
   * T018, T043: the SUCCESS and REJECTED rows of a submit (a), a refused second submit (b) and a
   * withdrawal and its refused repeat (e) carry domain RESIDENCY, the role STUDENT and the
   * recording instant as effective time (platform {@code AuditContext}, PR #125). Each step runs at
   * a later instant, so a row that took another step's time would fail. The event types and targets
   * stay D's proposal until A confirms them (15-approval-record-s2-f14 Q-A-1).
   */
  @Test
  @Tag("AC-S2-F14-009-03")
  void auditCarriesResidencyContext() {
    CancellationRequestRow pending = submit(assignment, "first");
    clock.advance(Duration.ofMinutes(1));
    assertConflict(() -> submit(assignment, "second"), "CANCELLATION_REQUEST_PENDING");
    clock.advance(Duration.ofMinutes(1));
    withdraw(pending.id());
    clock.advance(Duration.ofMinutes(1));
    assertConflict(() -> withdraw(pending.id()), "CANCELLATION_REQUEST_STATE_CONFLICT");

    assertResidencyContext(fixtures.auditRows(SUBMITTED, pending.id(), "SUCCESS"), NOW);
    assertResidencyContext(
        fixtures.auditRows(SUBMITTED, assignment, "REJECTED"), NOW.plus(Duration.ofMinutes(1)));
    assertResidencyContext(
        fixtures.auditRows(WITHDRAWN, pending.id(), "SUCCESS"), NOW.plus(Duration.ofMinutes(2)));
    assertResidencyContext(
        fixtures.auditRows(WITHDRAWN, pending.id(), "REJECTED"), NOW.plus(Duration.ofMinutes(3)));
  }

  private static void assertResidencyContext(List<Map<String, Object>> rows, Instant effectiveAt) {
    assertThat(rows).hasSize(1);
    Map<String, Object> row = rows.getFirst();
    assertThat(row.get("domain")).isEqualTo("RESIDENCY");
    assertThat(row.get("actor_role")).isEqualTo("STUDENT");
    assertThat(((Timestamp) row.get("effective_at")).toInstant()).isEqualTo(effectiveAt);
    assertThat(row.get("corrects_event_id")).isNull();
  }

  private CancellationRequestRow submit(UUID assignmentId, String reason) {
    return asStudent(student, () -> handler.submit(assignmentId, reason));
  }

  private CancellationRequestRow withdraw(UUID requestId) {
    return asStudent(student, () -> handler.withdraw(requestId));
  }

  private static void assertConflict(Runnable call, String code) {
    assertThatThrownBy(call::run)
        .isInstanceOfSatisfying(
            DomainException.class,
            e -> {
              assertThat(e.kind()).isEqualTo(ErrorKind.CONFLICT);
              assertThat(e.code()).isEqualTo(code);
            });
  }

  private static void assertNotFound(Runnable call) {
    assertThatThrownBy(call::run)
        .isInstanceOfSatisfying(
            DomainException.class,
            e -> {
              assertThat(e.kind()).isEqualTo(ErrorKind.NOT_FOUND);
              assertThat(e.code()).isEqualTo("NOT_FOUND");
            });
  }

  private static void assertValidation(Runnable call) {
    assertThatThrownBy(call::run)
        .isInstanceOfSatisfying(
            DomainException.class,
            e -> {
              assertThat(e.kind()).isEqualTo(ErrorKind.VALIDATION_FAILED);
              assertThat(e.details().getFirst().field()).isEqualTo("reason");
            });
  }
}
