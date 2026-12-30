package vn.edu.hust.dmhust.modules.accommodation.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * S2-F14 T080: 2.05's real scope check behind 2.08's real audit-history endpoint, on entries that
 * the real 2.05 commands wrote. 2.08's own tests of the endpoint use a double of the check.
 */
class ResidencyAuditHistoryIT extends ResidencyIT {

  private static final String HISTORY = "/api/audit-history?domain=ACCOMMODATION";

  private UUID elsewhere;
  private UUID far;

  @BeforeEach
  void anotherBuilding() {
    elsewhere = fixtures.housing().building(10);
    far = fixtures.housing().room(elsewhere, "3", fixtures.housing().roomType(2, SINCE), SINCE);
    inScope(staff, elsewhere);
  }

  /** A signed-in Accommodation Staff member of {@code buildings}. */
  private Session memberOf(UUID... buildings) {
    Session member = students.staff(RoleCode.ACCOMMODATION_STAFF);
    inScope(member.accountId(), buildings);
    return member;
  }

  private JsonNode history(Session member, String filter) throws Exception {
    Response response = call(HttpMethod.GET, HISTORY + filter, member, null);
    assertThat(response.status()).as("%s", response.body()).isEqualTo(200);
    return response.data();
  }

  private static String ofAssignment(UUID assignment) {
    return "&recordType=ROOM_ASSIGNMENT&recordRef=" + assignment;
  }

  private static List<String> targets(JsonNode page) {
    return page.get("items").valueStream().map(i -> i.get("recordRef").asText()).toList();
  }

  private UUID allocationEntry(UUID assignment) {
    return (UUID) fixtures.auditRows("ROOM_ALLOCATED", assignment, "SUCCESS").getFirst().get("id");
  }

  @Test
  @Tag("AC-S2-F14-009-06")
  @Tag("BR-AUTH-04")
  void staffSeeTheEntriesOfTheirBuildingAndNothingOfAnother() throws Exception {
    UUID mine = allocated(room);
    UUID other = allocated(far);
    Session member = memberOf(building);
    String byTheSameActor = "&actorId=" + staff;

    JsonNode page = history(member, byTheSameActor);

    assertThat(targets(page)).containsExactly(mine.toString());
    assertThat(page.toString())
        .as("no trace of the other building's entry")
        .doesNotContain(
            other.toString(),
            allocationEntry(other).toString(),
            far.toString(),
            elsewhere.toString(),
            studentOf(other).toString());
    assertThat(targets(history(member, ofAssignment(mine)))).containsExactly(mine.toString());
    assertThat(targets(history(memberOf(elsewhere), byTheSameActor)))
        .containsExactly(other.toString());
    assertThat(targets(history(memberOf(building, elsewhere), byTheSameActor)))
        .containsExactlyInAnyOrder(mine.toString(), other.toString());
  }

  @Test
  @Tag("AC-S2-F14-009-06")
  @Tag("BR-AUTH-04")
  void anOutOfScopeRecordIsAnsweredExactlyLikeAnUnknownOne() throws Exception {
    UUID other = allocated(far);
    Session member = memberOf(building);

    JsonNode hidden = history(member, ofAssignment(other));

    assertThat(targets(history(memberOf(elsewhere), ofAssignment(other))))
        .as("the entry exists")
        .containsExactly(other.toString());
    assertThat(hidden.get("items")).isEmpty();
    assertThat(hidden).isEqualTo(history(member, ofAssignment(UUID.randomUUID())));
  }

  @Test
  @Tag("AC-S2-F14-009-06")
  @Tag("BR-AUTH-04")
  void aMoveIsShownToStaffOfEitherBuildingOnly() throws Exception {
    UUID source = resident(room);
    UUID created = transfer(source, far, null).created().assignment().id();
    String move = event(created, "TRANSFERRED_IN").toString();
    String filter = "&recordType=RESIDENCY_EVENT&recordRef=" + move;

    assertThat(targets(history(memberOf(building), filter))).containsExactly(move);
    assertThat(targets(history(memberOf(elsewhere), filter))).containsExactly(move);
    assertThat(targets(history(memberOf(fixtures.housing().building(5)), filter))).isEmpty();
  }

  @Test
  @Tag("AC-S2-F14-009-06")
  @Tag("BR-AUTH-04")
  void aBuildingChangeAppliesToTheNextRequestOfTheSameSession() throws Exception {
    UUID mine = allocated(room);
    Session member = memberOf(elsewhere);

    assertThat(targets(history(member, ofAssignment(mine)))).isEmpty();
    inScope(member.accountId(), building);
    assertThat(targets(history(member, ofAssignment(mine)))).containsExactly(mine.toString());
  }
}
