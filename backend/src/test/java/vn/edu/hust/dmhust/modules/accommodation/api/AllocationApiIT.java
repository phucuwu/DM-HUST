package vn.edu.hust.dmhust.modules.accommodation.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.accommodation.support.AllocationIT;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** S2-F14 T067 and T071: T-1 and T-2 over HTTP (http-api.md section 4), with 2.04's double. */
class AllocationApiIT extends AllocationIT {

  private static final String CANDIDATES = "/api/allocation-candidates";
  private static final String ASSIGNMENTS = "/api/room-assignments";

  private Session member;

  @BeforeEach
  void setUp() {
    member = students.staff(RoleCode.ACCOMMODATION_STAFF);
    inScope(member.accountId(), building);
  }

  private Response list(Session session, Object roomId, String more) throws Exception {
    return call(HttpMethod.GET, CANDIDATES + "?roomId=" + roomId + more, session, null);
  }

  private Response post(Session session, Object body) throws Exception {
    return call(HttpMethod.POST, ASSIGNMENTS, session, body);
  }

  private static Map<String, Object> body(UUID roomId, Applied application) {
    return Map.of(
        "roomId", roomId,
        "applicationId", application.id(),
        "applicationRevision", application.revision());
  }

  private static List<String> names(JsonNode node) {
    return new ArrayList<>(node.propertyNames());
  }

  @Test
  @Tag("AC-S2-F14-001-02")
  @Tag("AC-S2-F14-001-03")
  void theQueueIsPagedInItsOwnOrderWithTheFirstWhoQualifies() throws Exception {
    Applied third = apply(studying(), 0, FEB_1, JUN_30);
    Applied first = apply(studying(), 2, FEB_1, JUN_30);
    Applied second = apply(studying(), 1, FEB_1, JUN_30);
    enrollment(first.student(), "WITHDRAWN");
    long assignments = count("room_assignment");

    Response page = list(member, room, "&page=0&size=2");

    assertThat(page.status()).isEqualTo(200);
    JsonNode data = page.data();
    assertThat(names(data))
        .containsExactlyInAnyOrder(
            "room",
            "evaluatedAt",
            "firstQualifyingApplicationId",
            "items",
            "page",
            "size",
            "totalElements",
            "totalPages");
    assertThat(data.get("firstQualifyingApplicationId").asText()).isEqualTo(second.id().toString());
    assertThat(data.get("totalElements").asInt()).isEqualTo(3);
    assertThat(data.get("totalPages").asInt()).isEqualTo(2);
    assertThat(data.get("room").get("roomId").asText()).isEqualTo(room.toString());
    JsonNode top = data.get("items").get(0);
    assertThat(names(top))
        .containsExactlyInAnyOrder(
            "applicationId",
            "applicationRevision",
            "reference",
            "position",
            "score",
            "applicationTime",
            "stayStart",
            "stayEnd",
            "preferences",
            "allocationClosesAt",
            "student",
            "result",
            "skipReason");
    assertThat(names(top.get("student")))
        .containsExactlyInAnyOrder("accountId", "studentId", "fullName");
    assertThat(top.get("applicationId").asText()).isEqualTo(first.id().toString());
    assertThat(top.get("result").asText()).isEqualTo("SKIPPED");
    assertThat(top.get("skipReason").asText()).isEqualTo("NOT_STUDYING");
    assertThat(data.get("items").get(1).get("result").asText()).isEqualTo("QUALIFIES");
    assertThat(data.get("items").get(1).get("skipReason").isNull()).isTrue();

    JsonNode rest = list(member, room, "&page=1&size=2").data();
    assertThat(rest.get("items")).hasSize(1);
    assertThat(rest.get("items").get(0).get("applicationId").asText())
        .isEqualTo(third.id().toString());
    assertThat(rest.get("items").get(0).get("position").asInt()).isEqualTo(3);
    assertThat(rest.get("firstQualifyingApplicationId").asText())
        .as("of the whole queue")
        .isEqualTo(second.id().toString());
    assertThat(count("room_assignment")).as("a read writes nothing").isEqualTo(assignments);
  }

  @Test
  @Tag("AC-S2-F14-001-01")
  void anAllocationAnswers201WithTheAssignment() throws Exception {
    Applied skipped = apply(studying(), 1, FEB_1, JUN_30);
    enrollment(skipped.student(), "ON_LEAVE");
    Applied candidate = apply();

    var raw = students.call(HttpMethod.POST, ASSIGNMENTS, member, body(room, candidate));

    assertThat(raw.getStatus()).as(raw.getContentAsString()).isEqualTo(201);
    JsonNode data = students.data(raw);
    assertThat(raw.getHeader("Location")).isEqualTo(ASSIGNMENTS + "/" + data.get("id").asText());
    assertThat(names(data))
        .containsExactlyInAnyOrder(
            "id",
            "version",
            "status",
            "room",
            "student",
            "applicationId",
            "previousAssignmentId",
            "startDate",
            "expectedEndDate",
            "reservedFrom",
            "reservedUntil",
            "checkedInAt",
            "checkedOutAt",
            "cancelledAt",
            "endReason",
            "cancellationKind",
            "skips",
            "createdAt");
    assertThat(data.get("status").asText()).isEqualTo("ALLOCATED");
    assertThat(data.get("version").asLong()).isZero();
    assertThat(data.get("startDate").asText()).isEqualTo("2027-02-01");
    assertThat(data.get("reservedFrom").asText()).isEqualTo("2027-01-31T17:00:00Z");
    assertThat(data.get("reservedUntil").asText()).isEqualTo("2027-06-30T17:00:00Z");
    assertThat(data.get("createdAt").asText()).isEqualTo("2027-01-10T05:00:00Z");
    assertThat(data.get("student").get("accountId").asText())
        .isEqualTo(candidate.student().toString());
    assertThat(data.get("skips")).hasSize(1);
    assertThat(data.get("skips").get(0).get("applicationId").asText())
        .isEqualTo(skipped.id().toString());
    assertThat(data.get("skips").get(0).get("queuePosition").asInt()).isEqualTo(1);
    assertThat(data.get("skips").get(0).get("reasonCode").asText()).isEqualTo("NOT_STUDYING");
  }

  @Test
  @Tag("AC-S2-F14-001-02")
  @Tag("AC-S2-F14-001-10")
  void aRefusalIsA409ThatNamesNoOtherCandidate() throws Exception {
    Applied higher = apply(studying(), 1, FEB_1, JUN_30);
    Applied lower = apply();

    Response refused = post(member, body(room, lower));

    assertThat(refused.status()).isEqualTo(409);
    assertThat(refused.errorCode()).isEqualTo("CANDIDATE_OUT_OF_ORDER");
    assertThat(refused.body().toString())
        .doesNotContain(higher.id().toString())
        .doesNotContain(higher.student().toString());
  }

  @Test
  @Tag("AC-S2-F14-001-06")
  void aRoomThatIsNotAllocatableRefusesTheWholeList() throws Exception {
    jdbc.update("UPDATE room SET status = 'INACTIVE' WHERE id = ?", room);

    Response refused = list(member, room, "");

    assertThat(refused.status()).isEqualTo(409);
    assertThat(refused.errorCode()).isEqualTo("ROOM_NOT_ALLOCATABLE");
  }

  @Test
  @Tag("AC-S2-F14-001-10")
  void invalidRequestsAre400() throws Exception {
    Applied candidate = apply();
    for (String field : List.of("roomId", "applicationId", "applicationRevision")) {
      Map<String, Object> incomplete = new HashMap<>(body(room, candidate));
      incomplete.remove(field);
      Response response = post(member, incomplete);
      assertThat(response.status()).as(field).isEqualTo(400);
      assertThat(response.errorCode()).isEqualTo("VALIDATION_FAILED");
      assertThat(response.error().get("details").get(0).get("field").asText()).isEqualTo(field);
    }
    Map<String, Object> extra = new HashMap<>(body(room, candidate));
    extra.put("startDate", "2027-02-01"); // the stay comes from the application
    assertThat(post(member, extra).error().get("details").get(0).get("code").asText())
        .isEqualTo("UNKNOWN_FIELD");
    assertThat(post(member, null).status()).isEqualTo(400);
    assertThat(list(member, "not-a-uuid", "").status()).isEqualTo(400);
    assertThat(list(member, room, "&size=101").status()).isEqualTo(400);
    assertThat(call(HttpMethod.GET, CANDIDATES, member, null).status()).isEqualTo(400);
    assertThat(count("room_assignment WHERE room_id = '" + room + "'")).isZero();
  }

  @Test
  @Tag("AC-S2-F14-009-01")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void onlyAccommodationStaffMayListOrAllocate() throws Exception {
    Applied candidate = apply();
    List<Session> refused =
        List.of(
            students.staff(RoleCode.HOUSING_MANAGER),
            students.staff(RoleCode.FINANCE_STAFF),
            students.staff(RoleCode.MAINTENANCE_STAFF),
            students.administrator(),
            students.approved("alloc-api"));
    for (Session session : refused) {
      assertThat(list(session, room, "").errorCode()).isEqualTo("FORBIDDEN");
      Response response = post(session, body(room, candidate));
      assertThat(response.status()).isEqualTo(403);
      assertThat(response.errorCode()).isEqualTo("FORBIDDEN");
      // The operation is checked before the body, so its content reveals nothing.
      assertThat(post(session, Map.of()).status()).isEqualTo(403);
    }
    assertThat(list(null, room, "").status()).isEqualTo(401);
    assertThat(post(null, body(room, candidate)).status()).isEqualTo(401);
    Response noCsrf = callWithoutCsrf(HttpMethod.POST, ASSIGNMENTS, member);
    assertThat(noCsrf.status()).isEqualTo(403);
    assertThat(noCsrf.errorCode()).isEqualTo("CSRF_INVALID");
    assertThat(count("room_assignment WHERE room_id = '" + room + "'")).isZero();
  }

  @Test
  @Tag("AC-S2-F14-009-02")
  @Tag("BR-AUTH-04")
  void aRoomOutsideTheCurrentScopeIsAnsweredLikeAMissingOne() throws Exception {
    Applied candidate = apply();
    UUID elsewhere = fixtures.room();
    for (UUID target : List.of(elsewhere, UUID.randomUUID())) {
      assertThat(list(member, target, "").status()).isEqualTo(404);
      Response response = post(member, body(target, candidate));
      assertThat(response.status()).isEqualTo(404);
      assertThat(response.errorCode()).isEqualTo("NOT_FOUND");
    }

    jdbc.update(
        "UPDATE staff_building_assignment SET ended_at = now(), ended_by = account_id,"
            + " end_reason = 'REMOVED' WHERE account_id = ?",
        member.accountId());
    assertThat(list(member, room, "").status()).as("the next request sees it").isEqualTo(404);
    assertThat(post(member, body(room, candidate)).status()).isEqualTo(404);
  }
}
