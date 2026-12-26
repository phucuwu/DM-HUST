package vn.edu.hust.dmhust.modules.accommodation.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** T-3 to T-14 of http-api.md over HTTP, with real signed-in accounts. */
class ResidencyApiIT extends ResidencyIT {

  private static final String ASSIGNMENTS = "/api/room-assignments";
  private static final String REQUESTS = "/api/cancellation-requests";
  private static final String EVENTS = "/api/residency-events";

  private Session member;

  @BeforeEach
  void setUp() {
    member = students.staff(RoleCode.ACCOMMODATION_STAFF);
    inScope(member.accountId(), building);
  }

  private Response get(String url) throws Exception {
    return call(HttpMethod.GET, url, member, null);
  }

  private Response post(String url, Object body) throws Exception {
    return call(HttpMethod.POST, url, member, body);
  }

  private String at(UUID assignment, String action) {
    return ASSIGNMENTS + "/" + assignment + "/" + action;
  }

  /** Signs the member in again: sessions end while the test clock moves by months. */
  private void on(java.time.Instant instant) {
    clock.set(instant);
    setUpSession();
  }

  private void setUpSession() {
    member = students.staff(RoleCode.ACCOMMODATION_STAFF);
    inScope(member.accountId(), building);
  }

  @Test
  @Tag("AC-S2-F14-002-01")
  @Tag("AC-S2-F14-002-02")
  @Tag("AC-S2-F14-003-01")
  @Tag("AC-S2-F14-006-01")
  @Tag("AC-S2-F14-007-01")
  void aStayIsRecordedFromArrivalToDepartureAndItsHistoryIsShown() throws Exception {
    UUID id = allocated(room);
    UUID target = room(1);
    on(ARRIVAL);

    Response arrived = post(at(id, "check-in"), null);
    assertThat(arrived.status()).as("%s", arrived.body()).isEqualTo(200);
    assertThat(arrived.data().get("alreadyCompleted").asBoolean()).isFalse();
    assertThat(arrived.data().get("assignment").get("status").asText()).isEqualTo("CHECKED_IN");
    Response repeated = post(at(id, "check-in"), Map.of("effectiveAt", ARRIVAL.toString()));
    assertThat(repeated.data().get("alreadyCompleted").asBoolean()).isTrue();

    Response moved =
        post(at(id, "transfer"), Map.of("targetRoomId", target, "reason", "Broken heater"));
    assertThat(moved.status()).as("%s", moved.body()).isEqualTo(201);
    JsonNode closed = moved.data().get("closed");
    JsonNode created = moved.data().get("created");
    assertThat(closed.get("endReason").asText()).isEqualTo("TRANSFER");
    assertThat(created.get("previousAssignmentId").asText()).isEqualTo(id.toString());
    assertThat(created.get("room").get("roomId").asText()).isEqualTo(target.toString());
    UUID second = UUID.fromString(created.get("id").asText());

    Response left = post(at(second, "checkout"), Map.of("reason", "Went home"));
    assertThat(left.status()).as("%s", left.body()).isEqualTo(200);
    assertThat(left.data().get("assignment").get("status").asText()).isEqualTo("CHECKED_OUT");
    assertThat(left.data().get("clearance").get("status").asText()).isEqualTo("PENDING");
    assertThat(left.data().get("clearance").propertyNames())
        .as("no finance data")
        .containsExactlyInAnyOrder("id", "stayId", "status", "openedAt");

    JsonNode detail = get(ASSIGNMENTS + "/" + id).data();
    assertThat(detail.get("events").valueStream().map(e -> e.get("type").asText()))
        .containsExactly("ALLOCATED", "CHECKED_IN", "TRANSFERRED_OUT");
    assertThat(detail.get("cancellationRequests")).isEmpty();
  }

  @Test
  @Tag("AC-S2-F14-009-02")
  @Tag("BR-AUTH-04")
  void theListIsFilteredAndLimitedToTheMembersBuildings() throws Exception {
    UUID mine = allocated(room);
    UUID other = allocated(room(1));
    UUID elsewhere = fixtures.allocated(studying());
    UUID farRoom = (UUID) row(elsewhere).get("room_id");

    assertThat(ids(get(ASSIGNMENTS))).containsExactlyInAnyOrder(mine, other);
    assertThat(ids(get(ASSIGNMENTS + "?roomId=" + room))).containsExactly(mine);
    assertThat(ids(get(ASSIGNMENTS + "?buildingId=" + building + "&status=ALLOCATED")))
        .containsExactlyInAnyOrder(mine, other);
    assertThat(ids(get(ASSIGNMENTS + "?status=CHECKED_IN"))).isEmpty();
    assertThat(ids(get(ASSIGNMENTS + "?studentAccountId=" + studentOf(other))))
        .containsExactly(other);
    assertThat(ids(get(ASSIGNMENTS + "?roomId=" + farRoom))).isEmpty();
    assertThat(ids(get(ASSIGNMENTS + "?buildingId=" + UUID.randomUUID()))).isEmpty();
    assertThat(ids(get(ASSIGNMENTS + "?studentAccountId=" + studentOf(elsewhere)))).isEmpty();
    assertThat(get(ASSIGNMENTS + "?size=1&sort=createdAt,asc").data().get("totalPages").asInt())
        .isEqualTo(2);
    assertThat(get(ASSIGNMENTS + "?status=UNKNOWN").status()).isEqualTo(400);
    assertThat(get(ASSIGNMENTS + "?sort=roomId,asc").status()).isEqualTo(400);
    assertThat(get(ASSIGNMENTS + "/" + elsewhere).status()).isEqualTo(404);
    for (String action : List.of("check-in", "checkout")) {
      assertThat(post(at(elsewhere, action), null).status()).as(action).isEqualTo(404);
    }
    assertThat(post(at(elsewhere, "cancel"), Map.of("reason", "x")).status()).isEqualTo(404);
    assertThat(
            post(at(elsewhere, "transfer"), Map.of("targetRoomId", room, "reason", "x")).status())
        .isEqualTo(404);
  }

  private static List<UUID> ids(Response page) {
    assertThat(page.status()).as("%s", page.body()).isEqualTo(200);
    return page.data()
        .get("items")
        .valueStream()
        .map(i -> UUID.fromString(i.get("id").asText()))
        .toList();
  }

  @Test
  @Tag("AC-S2-F14-004-04")
  void requestsAreListedAndDecided() throws Exception {
    UUID first = request(allocated(room));
    clock.advance(java.time.Duration.ofMinutes(1));
    UUID second = request(allocated(room));

    assertThat(ids(get(REQUESTS + "?status=PENDING"))).containsExactly(first, second);
    assertThat(ids(get(REQUESTS + "?sort=submittedAt,desc"))).containsExactly(second, first);
    Response approved = post(REQUESTS + "/" + first + "/approve", null);
    assertThat(approved.status()).as("%s", approved.body()).isEqualTo(200);
    assertThat(approved.data().get("status").asText()).isEqualTo("APPROVED");
    assertThat(approved.data().get("decidedBy").asText()).isEqualTo(member.accountId().toString());
    Response rejected = post(REQUESTS + "/" + second + "/reject", Map.of("reason", "Too late"));
    assertThat(rejected.data().get("decisionReason").asText()).isEqualTo("Too late");
    Response again = post(REQUESTS + "/" + first + "/reject", null);
    assertThat(again.status()).isEqualTo(409);
    assertThat(again.errorCode()).isEqualTo("CANCELLATION_REQUEST_STATE_CONFLICT");
  }

  @Test
  @Tag("AC-S2-F14-007-01")
  @Tag("AC-S2-F14-007-04")
  void anEventIsCorrectedThenReversed() throws Exception {
    UUID id = resident(room);
    on(hanoi(FEB_1, 12));
    String event = EVENTS + "/" + event(id, "CHECKED_IN");

    Response corrected =
        post(
            event + "/corrections",
            Map.of("correctedEffectiveAt", hanoi(FEB_1, 8), "reason", "Typed wrongly"));
    assertThat(corrected.status()).as("%s", corrected.body()).isEqualTo(201);
    assertThat(corrected.data().get("type").asText()).isEqualTo("CORRECTED");
    assertThat(corrected.data().get("oldValues").get("effectiveAt").asText())
        .isEqualTo(ARRIVAL.toString());
    Response reversed = post(event + "/reversal", Map.of("reason", "Wrong student"));
    assertThat(reversed.status()).as("%s", reversed.body()).isEqualTo(201);
    assertThat(reversed.data().get("type").asText()).isEqualTo("REVERSED");
    Response again = post(event + "/reversal", Map.of("reason", "Wrong student"));
    assertThat(again.status()).isEqualTo(409);
    assertThat(again.errorCode()).isEqualTo("RESIDENCY_EVENT_NOT_CORRECTABLE");
    JsonNode history = get(ASSIGNMENTS + "/" + id).data();
    assertThat(history.get("assignment").get("status").asText()).isEqualTo("ALLOCATED");
    assertThat(history.get("events").size()).isEqualTo(4);

    String unknown = EVENTS + "/" + UUID.randomUUID();
    assertThat(field(post(unknown + "/corrections", null))).isEqualTo("correctedEffectiveAt");
    assertThat(field(post(unknown + "/corrections", Map.of("correctedEffectiveAt", ARRIVAL))))
        .isEqualTo("reason");
    assertThat(field(post(unknown + "/reversal", null))).isEqualTo("reason");
    assertThat(post(unknown + "/reversal", Map.of("reason", "x")).status()).isEqualTo(404);
  }

  @Test
  @Tag("AC-S2-F14-005-01")
  @Tag("AC-S2-F14-005-02")
  @Tag("AC-S2-F14-007-03")
  @Tag("AC-S2-F14-002-06")
  void theWorkListsAnswerPages() throws Exception {
    UUID single = room(1);
    UUID overstaying = resident(single);
    clock.set(NOW);
    UUID noShow = allocated(room);
    UUID next = allocated(single, studying(), JUL_1, DEC_31);
    enrollment(studentOf(next), "GRADUATED");
    on(hanoi(JUL_1, 9));

    assertThat(ids(get("/api/no-show-review"))).containsExactly(noShow);
    assertThat(ids(get("/api/enrollment-review"))).containsExactly(next);
    JsonNode conflict = get("/api/overstay-conflicts").data().get("items").get(0);
    assertThat(conflict.get("room").get("roomId").asText()).isEqualTo(single.toString());
    assertThat(conflict.get("overstaying").get(0).get("id").asText())
        .isEqualTo(overstaying.toString());
    assertThat(conflict.get("conflicting").get(0).get("id").asText()).isEqualTo(next.toString());

    Response cancelled = post(at(noShow, "cancel"), Map.of("reason", "Never came"));
    assertThat(cancelled.status()).as("%s", cancelled.body()).isEqualTo(200);
    assertThat(cancelled.data().get("cancellationKind").asText()).isEqualTo("STAFF");
  }

  @Test
  @Tag("AC-S2-F14-003-01")
  @Tag("AC-S2-F14-005-02")
  void invalidBodiesAre400BeforeAnyLookup() throws Exception {
    UUID unknown = UUID.randomUUID();

    assertThat(field(post(at(unknown, "transfer"), null))).isEqualTo("targetRoomId");
    assertThat(field(post(at(unknown, "transfer"), Map.of("targetRoomId", room))))
        .isEqualTo("reason");
    assertThat(field(post(at(unknown, "cancel"), null))).isEqualTo("reason");
    assertThat(field(post(at(unknown, "cancel"), Map.of("reason", "x".repeat(1001)))))
        .isEqualTo("reason");
    assertThat(post(at(unknown, "check-in"), Map.of("effectiveAt", "yesterday")).status())
        .isEqualTo(400);
    assertThat(post(at(unknown, "checkout"), Map.of("fee", 1)).status()).isEqualTo(400);
    assertThat(post(at(unknown, "check-in"), null).status()).isEqualTo(404);
  }

  private static String field(Response response) {
    assertThat(response.status()).isEqualTo(400);
    assertThat(response.errorCode()).isEqualTo("VALIDATION_FAILED");
    return response.error().get("details").get(0).get("field").asText();
  }

  @Test
  @Tag("AC-S2-F14-009-01")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void onlyAccommodationStaffReachTheseEndpoints() throws Exception {
    UUID id = allocated(room);
    UUID request = request(id);
    List<String> reads =
        List.of(
            ASSIGNMENTS,
            ASSIGNMENTS + "/" + id,
            REQUESTS,
            "/api/no-show-review",
            "/api/overstay-conflicts",
            "/api/enrollment-review");
    List<String> writes =
        List.of(
            at(id, "check-in"),
            at(id, "transfer"),
            at(id, "checkout"),
            at(id, "cancel"),
            REQUESTS + "/" + request + "/approve",
            REQUESTS + "/" + request + "/reject",
            EVENTS + "/" + event(id, "ALLOCATED") + "/corrections",
            EVENTS + "/" + event(id, "ALLOCATED") + "/reversal");
    Map<String, Object> before = state();
    for (Session session :
        List.of(
            students.staff(RoleCode.HOUSING_MANAGER),
            students.staff(RoleCode.FINANCE_STAFF),
            students.staff(RoleCode.MAINTENANCE_STAFF),
            students.administrator(),
            students.approved("residency-api"))) {
      for (String url : reads) {
        assertThat(call(HttpMethod.GET, url, session, null).status()).as(url).isEqualTo(403);
      }
      for (String url : writes) {
        Response refused = call(HttpMethod.POST, url, session, Map.of());
        assertThat(refused.status()).as(url).isEqualTo(403);
        assertThat(refused.errorCode()).isEqualTo("FORBIDDEN");
      }
    }
    for (String url : reads) {
      assertThat(call(HttpMethod.GET, url, null, null).status()).as(url).isEqualTo(401);
    }
    for (String url : writes) {
      assertThat(call(HttpMethod.POST, url, null, Map.of()).status()).as(url).isEqualTo(401);
      assertThat(callWithoutCsrf(HttpMethod.POST, url, member).errorCode())
          .as(url)
          .isEqualTo("CSRF_INVALID");
    }
    assertThat(state()).isEqualTo(before);
  }
}
