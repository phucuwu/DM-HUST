package vn.edu.hust.dmhust.modules.accommodation.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.accommodation.support.ClearanceIT;
import vn.edu.hust.dmhust.modules.finance.contract.ReadinessBlock;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.notification.contract.AccommodationAuditScope;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** T-17 to T-19 of http-api.md over HTTP, with real signed-in accounts (S2-F14 T134). */
class ClearanceApiIT extends ClearanceIT {

  private static final String CLEARANCES = "/api/clearances";
  private static final String ITEMS = "/api/clearance-review-items";

  @Autowired private List<AccommodationAuditScope> scopes;

  /** Signs in after the last clock change: sessions end while the test clock moves by weeks. */
  private Session member(UUID... buildings) {
    Session member = students.staff(RoleCode.ACCOMMODATION_STAFF);
    inScope(member.accountId(), buildings);
    return member;
  }

  private Response get(String url, Session as) throws Exception {
    return call(HttpMethod.GET, url, as, null);
  }

  private Response resolve(UUID item, Session as, Object body) throws Exception {
    return call(HttpMethod.POST, ITEMS + "/" + item + "/resolve", as, body);
  }

  private UUID raised(UUID assignment) {
    finance.answer(studentOf(assignment), ReadinessBlock.POSITIVE_POSTED_BALANCE);
    finance.change(studentOf(assignment));
    jobs.pollFinance();
    return (UUID) itemsOf(assignment).getFirst().get("id");
  }

  private static List<String> ids(Response page) {
    assertThat(page.status()).as("%s", page.body()).isEqualTo(200);
    return page.data().get("items").valueStream().map(i -> i.get("id").asText()).toList();
  }

  @Test
  @Tag("AC-S2-F14-006-05")
  @Tag("BR-AUTH-04")
  void staffSeeTheStateTheCategoriesAndTheReferenceTimeOnly() throws Exception {
    UUID id = departed(room);
    Session member = member(building);
    String url = CLEARANCES + "/" + clearanceId(id);

    JsonNode fresh = get(url, member).data();
    assertThat(fresh.get("status").asText()).isEqualTo("PENDING");
    assertThat(fresh.get("blockingCategories").isNull()).as("not evaluated yet").isTrue();
    assertThat(fresh.get("referenceTime").isNull()).isTrue();

    finance.answer(studentOf(id), ReadinessBlock.POSITIVE_POSTED_BALANCE);
    clearances.evaluate(studentOf(id));

    JsonNode shown = get(url, member).data();
    assertThat(shown.propertyNames())
        .containsExactlyInAnyOrder(
            "id",
            "stayId",
            "status",
            "openedAt",
            "blockingCategories",
            "referenceTime",
            "finalizedAt",
            "room",
            "student");
    assertThat(shown.get("blockingCategories").valueStream().map(JsonNode::asText))
        .containsExactly("POSITIVE_POSTED_BALANCE");
    assertThat(shown.get("referenceTime").asText()).isEqualTo(ARRIVAL.toString());
    assertThat(shown.get("room").get("roomId").asText()).isEqualTo(room.toString());
    assertThat(shown.get("student").get("accountId").asText()).isEqualTo(studentOf(id).toString());

    assertThat(ids(get(CLEARANCES, member))).containsExactly(clearanceId(id).toString());
    assertThat(ids(get(CLEARANCES + "?status=PENDING&sort=openedAt,desc", member))).hasSize(1);
    assertThat(ids(get(CLEARANCES + "?status=FINAL", member))).isEmpty();
    assertThat(get(CLEARANCES + "?status=UNKNOWN", member).status()).isEqualTo(400);
    assertThat(get(CLEARANCES + "?sort=status,asc", member).status()).isEqualTo(400);
  }

  @Test
  @Tag("AC-S2-F14-009-02")
  @Tag("BR-AUTH-04")
  void onlyStaffOfTheLastRoomsBuildingReachIt() throws Exception {
    UUID id = cleared(room);
    UUID item = raised(id);
    UUID elsewhere = fixtures.housing().building(3);
    Session other = member(elsewhere);
    Session nowhere = member();

    for (Session outsider : List.of(other, nowhere)) {
      assertThat(ids(get(CLEARANCES, outsider))).isEmpty();
      assertThat(ids(get(ITEMS, outsider))).isEmpty();
      assertThat(get(CLEARANCES + "/" + clearanceId(id), outsider).status()).isEqualTo(404);
      assertThat(resolve(item, outsider, null).status()).isEqualTo(404);
    }
    assertThat(get(CLEARANCES + "/" + UUID.randomUUID(), other).status()).isEqualTo(404);
    assertThat(resolve(UUID.randomUUID(), other, null).status()).isEqualTo(404);
    assertThat(itemsOf(id).getFirst()).containsEntry("resolved_at", null);

    inScope(other.accountId(), building);
    assertThat(ids(get(CLEARANCES, other))).as("the next request").hasSize(1);
    assertThat(ids(get(ITEMS, other))).containsExactly(item.toString());
  }

  @Test
  @Tag("AC-S2-F14-009-01")
  @Tag("BR-AUTH-49")
  void onlyAccommodationStaffMayCall() throws Exception {
    UUID id = cleared(room);
    UUID item = raised(id);
    for (RoleCode role : RoleCode.values()) {
      if (role == RoleCode.STUDENT || role == RoleCode.ACCOMMODATION_STAFF) {
        continue;
      }
      Session wrong = students.staff(role);
      assertThat(get(CLEARANCES, wrong).status()).as("%s", role).isEqualTo(403);
      assertThat(get(CLEARANCES + "/" + clearanceId(id), wrong).status()).isEqualTo(403);
      assertThat(get(ITEMS, wrong).status()).isEqualTo(403);
      assertThat(resolve(item, wrong, null).status()).isEqualTo(403);
    }
    Session owner = students.approved("clearance-api");
    assertThat(get(CLEARANCES, owner).status()).isEqualTo(403);
    assertThat(get(ITEMS, owner).status()).isEqualTo(403);
    assertThat(resolve(item, owner, null).status()).isEqualTo(403);
    assertThat(get(CLEARANCES, null).status()).isEqualTo(401);
    assertThat(get(ITEMS, null).status()).isEqualTo(401);
    assertThat(itemsOf(id).getFirst()).containsEntry("resolved_at", null);
  }

  @Test
  @Tag("AC-S2-F14-006-07")
  @Tag("AC-S2-F14-006-08")
  @Tag("AC-S2-F14-009-03")
  void anItemIsReviewedOnceAndLeavesTheOpenList() throws Exception {
    UUID id = cleared(room);
    UUID item = raised(id);
    Session member = member(building);
    Map<String, Object> clearance = clearanceOf(id);
    JsonNode open = get(ITEMS, member).data().get("items").get(0);
    assertThat(open.propertyNames())
        .containsExactlyInAnyOrder(
            "id",
            "clearanceId",
            "stayId",
            "raisedAt",
            "blockingCategories",
            "resolvedAt",
            "resolvedBy",
            "note",
            "room",
            "student");

    assertThat(resolve(item, member, Map.of("note", "x".repeat(1001))).status()).isEqualTo(400);
    Response done = resolve(item, member, Map.of("note", " Student will pay in March "));

    assertThat(done.status()).as("%s", done.body()).isEqualTo(200);
    assertThat(done.data().get("note").asText()).isEqualTo("Student will pay in March");
    assertThat(done.data().get("resolvedBy").asText()).isEqualTo(member.accountId().toString());
    assertThat(done.data().get("resolvedAt").asText()).isEqualTo(ARRIVAL.toString());
    assertThat(ids(get(ITEMS, member))).isEmpty();
    assertThat(clearanceOf(id)).as("still final").isEqualTo(clearance);
    Map<String, Object> stored = itemsOf(id).getFirst();

    Response again = resolve(item, member, Map.of("note", "Another"));

    assertThat(again.status()).isEqualTo(409);
    assertThat(again.body().toString()).contains("CLEARANCE_REVIEW_ITEM_RESOLVED");
    assertThat(itemsOf(id).getFirst()).isEqualTo(stored);
    assertThat(fixtures.auditRows("CLEARANCE_REVIEW_ITEM_RESOLVED", clearanceId(id), "SUCCESS"))
        .singleElement()
        .satisfies(a -> assertThat(a).containsEntry("actor_account_id", member.accountId()));
    assertThat(fixtures.auditRows("CLEARANCE_REVIEW_ITEM_RESOLVED", clearanceId(id), "REJECTED"))
        .hasSize(1);
  }

  @Test
  @Tag("AC-S2-F14-006-08")
  void aNoteIsOptionalAndAVoidClearanceHasNoOpenItem() throws Exception {
    UUID id = cleared(room);
    UUID item = raised(id);
    clock.set(NOW);
    UUID other = cleared(room(1));
    raised(other);
    reverse(event(other, "CHECKED_OUT"));
    Session member = member(building);

    assertThat(ids(get(ITEMS, member)))
        .as("the void one is not open")
        .containsExactly(item.toString());
    Response done = resolve(item, member, null);
    assertThat(done.status()).isEqualTo(200);
    assertThat(done.data().get("note").isNull()).isTrue();
    assertThat(itemsOf(other)).as("kept").hasSize(1);
  }

  @Test
  @Tag("AC-S2-F14-009-06")
  @Tag("BR-AUTH-04")
  void itsAuditEntriesAreInScopeForThatBuildingOnly() {
    UUID id = cleared(room);
    raised(id);
    List<UUID> entries =
        jdbc.queryForList(
            "SELECT id FROM audit_event WHERE target_type = 'CLEARANCE' AND target_id = ?",
            UUID.class,
            clearanceId(id).toString());
    AccommodationAuditScope scope =
        scopes.stream().filter(s -> "RESIDENCY".equals(s.domain())).findFirst().orElseThrow();

    assertThat(entries).hasSize(2);
    assertThat(scope.inScope(staff, entries)).containsExactlyInAnyOrderElementsOf(entries);
    assertThat(scope.inScope(staffOf(fixtures.housing().building(3)), entries)).isEmpty();
  }
}
