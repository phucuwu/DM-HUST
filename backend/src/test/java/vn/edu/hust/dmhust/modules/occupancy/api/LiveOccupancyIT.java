package vn.edu.hust.dmhust.modules.occupancy.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.occupancy.application.occupancy.OccupancyBuildingResult;
import vn.edu.hust.dmhust.modules.occupancy.application.occupancy.OccupancyReportResult;
import vn.edu.hust.dmhust.modules.occupancy.application.occupancy.OccupancyRoomResult;
import vn.edu.hust.dmhust.modules.occupancy.application.occupancy.ReadOccupancyHandler;
import vn.edu.hust.dmhust.support.OpenApiContractSupport;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * S2-F14 C-18: the dashboard over real assignments, which the real commands of 2.05 make. Each step
 * is compared with a tally of the stored statuses, which the report itself does not read.
 */
class LiveOccupancyIT extends ResidencyIT {

  private static final String URL = "/api/occupancy";

  @Autowired private ReadOccupancyHandler occupancy;

  private String code;

  @BeforeEach
  void readBuildingCode() {
    code = codeOf(building);
  }

  @Test
  @Tag("AC-S1-F05-001-01")
  @Tag("BR-RM-40")
  @Tag("BR-RM-52")
  @Tag("BR-RM-56")
  void aBedIsReservedFromTheStartAndOccupiedFromArrivalToDeparture() {
    UUID place = room(3);
    UUID first = allocated(place);
    UUID second = allocated(place);
    // Allocated for February: nothing is reserved yet, and that is a known zero.
    assertCounts(place, 0, 0, 3);

    clock.set(ARRIVAL);
    assertCounts(place, 2, 0, 1);

    checkIn(first, null);
    assertCounts(place, 2, 1, 1);

    cancel(second);
    assertCounts(place, 1, 1, 2);

    clock.set(hanoi(FEB_1.plusDays(9), 9));
    checkOut(first, null);
    assertCounts(place, 0, 0, 3);
  }

  @Test
  @Tag("AC-S1-F05-001-01")
  @Tag("BR-RM-40")
  @Tag("BR-RM-52")
  @Tag("BR-RM-56")
  void aTransferMovesTheResidentAndItsReversalMovesThemBack() {
    UUID from = room(2);
    UUID to = room(2);
    UUID source = resident(from);
    assertCounts(from, 1, 1, 1);

    clock.set(ARRIVAL.plusSeconds(3600));
    transfer(source, to, null);
    assertCounts(from, 0, 0, 2);
    assertCounts(to, 1, 1, 1);

    reverse(event(source, "TRANSFERRED_OUT"));
    assertCounts(from, 1, 1, 1);
    assertCounts(to, 0, 0, 2);
  }

  @Test
  @Tag("AC-S1-F05-001-05")
  @Tag("BR-RM-01")
  @Tag("BR-RM-40")
  void afterTheLastDayAResidentKeepsTheBedAndANoShowDoesNot() {
    UUID place = room(3);
    allocated(place);
    resident(place);

    clock.set(hanoi(JUL_1, 0).minusSeconds(1));
    assertThat(roomOf(place).reserved()).isEqualTo(2);
    assertThat(roomOf(place).physical()).isOne();

    clock.set(hanoi(JUL_1, 0));
    OccupancyRoomResult after = roomOf(place);
    assertThat(after.reserved()).isOne();
    assertThat(after.physical()).isOne();
    assertThat(after.freeCapacity()).isEqualTo(2);
  }

  @Test
  @Tag("AC-S1-F05-001-06")
  @Tag("BR-RM-01")
  @Tag("BR-RM-39")
  @Tag("BR-RM-43")
  @Tag("BR-RM-56")
  @Tag("BR-RT-11")
  @Tag("BR-RT-19")
  void aTypeChangeGivesItsBedsFromItsDayOn() {
    UUID place = room(3);
    allocated(place);
    resident(place);
    LocalDate change = FEB_1.plusDays(9);
    fixtures.housing().association(place, type(4, "ACTIVE"), change);

    clock.set(hanoi(change, 0).minusSeconds(1));
    assertCounts(place, 2, 1, 1);
    assertThat(roomOf(place).totalBeds()).isEqualTo(3);

    clock.set(hanoi(change, 0));
    assertCounts(place, 2, 1, 2);
    assertThat(roomOf(place).totalBeds()).isEqualTo(4);
  }

  @Test
  @Tag("AC-S1-F05-001-07")
  @Tag("BR-RM-05")
  @Tag("BR-RM-15")
  @Tag("BR-RM-40")
  @Tag("BR-RM-52")
  @Tag("BR-RM-53")
  @Tag("BR-RT-22")
  void freeBedsDoNotMakeAnInactiveRoomOrTypeEligible() {
    // The current type is Inactive and an Active one is pending: only the current type decides.
    var closing = type(4, "ACTIVE");
    UUID pending = fixtures.housing().room(building, "1", closing, SINCE);
    // A future stay made before the type is deactivated persists.
    allocated(pending);
    UUID closed = room(4);
    UUID left = resident(closed);
    jdbc.update("UPDATE room_type SET status = 'INACTIVE' WHERE id = ?", closing.id());
    LocalDate change = FEB_1.plusDays(9);
    fixtures.housing().association(pending, type(4, "ACTIVE"), change);
    assertThat(roomOf(pending).allocatableNow()).isFalse();
    clock.set(hanoi(change, 0).minusSeconds(1));
    assertCounts(pending, 1, 0, 3);
    assertThat(roomOf(pending).allocatableNow()).isFalse();
    clock.set(hanoi(change, 0));
    assertCounts(pending, 1, 0, 3);
    assertThat(roomOf(pending).allocatableNow()).isTrue();

    // Everyone has left the room and it is Inactive: four free beds, history kept, not eligible.
    checkOut(left, null);
    roomStatus(closed, "INACTIVE");
    assertCounts(closed, 0, 0, 4);
    assertThat(roomOf(closed).allocatableNow()).isFalse();
    assertThat(tally(closed, "status = 'CHECKED_OUT'", null)).isOne();
  }

  @Test
  @Tag("AC-S1-F05-001-08")
  @Tag("BR-RM-40")
  @Tag("BR-RM-56")
  void buildingTotalsAreTheSumOfTheirRoomsAndReadingChangesNothing() {
    UUID place = room(3);
    allocated(place);
    resident(place);
    roomStatus(room, "UNDER_MAINTENANCE");
    var before = state();

    OccupancyReportResult report = report();

    assertThat(report.source()).isEqualTo("LIVE");
    assertThat(report.reference()).isEqualTo(clock.instant());
    // The room of the set-up has 2 beds and nobody.
    assertThat(report.buildings())
        .containsExactly(new OccupancyBuildingResult(code, 5L, 2L, 1L, 3L));
    assertThat(roomOf(place).allocatableNow()).isTrue();
    assertThat(roomOf(room).allocatableNow()).isFalse();
    assertThat(report()).isEqualTo(report);
    assertThat(state()).isEqualTo(before);
  }

  @Test
  @Tag("AC-S1-F05-001-01")
  @Tag("AC-S1-F05-002-05")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  @Tag("BR-RM-40")
  @Tag("BR-RM-52")
  @Tag("BR-RM-56")
  void eachReaderSeesTheRealRoomsOfTheirCurrentBuildings() throws Exception {
    resident(room);
    UUID elsewhere = fixtures.housing().building(5);
    String otherCode = codeOf(elsewhere);
    fixtures.housing().room(elsewhere, "1", type(4, "ACTIVE"), SINCE);
    Session manager = students.staff(RoleCode.HOUSING_MANAGER);
    Session local = students.staff(RoleCode.ACCOMMODATION_STAFF);
    Session finance = students.staff(RoleCode.FINANCE_STAFF);

    assertThat(call(HttpMethod.GET, URL, finance, null).status()).isEqualTo(403);
    assertThat(data(URL, local).get("rooms")).isEmpty();

    inScope(local.accountId(), building);
    JsonNode own = data(URL, local);
    assertThat(own.get("source").asText()).isEqualTo("LIVE");
    assertThat(sourcesInTheContract()).contains("LIVE");
    assertThat(own.get("buildings")).hasSize(1);
    assertThat(own.at("/buildings/0/building").asText()).isEqualTo(code);
    assertThat(own.get("rooms")).hasSize(1);
    JsonNode only = own.at("/rooms/0");
    assertThat(only.get("roomId").asText()).isEqualTo(room.toString());
    assertThat(only.get("roomStatus").asText()).isEqualTo("Available");
    assertThat(only.get("reserved").asInt()).isOne();
    assertThat(only.get("physical").asInt()).isOne();

    // A building outside the scope looks like one that does not exist.
    for (String hidden : List.of(otherCode, "no-such-building")) {
      JsonNode none = data(URL + "?building=" + hidden, local);
      assertThat(none.get("rooms")).isEmpty();
      assertThat(none.get("buildings")).isEmpty();
    }
    assertThat(data(URL + "?roomStatus=Inactive", local).get("rooms")).isEmpty();
    assertThat(data(URL + "?building=" + otherCode, manager).at("/buildings/0/totalBeds").asInt())
        .isEqualTo(4);
    assertThat(data(URL + "?building=" + code, manager).at("/buildings/0/physical").asInt())
        .isOne();

    jdbc.update("DELETE FROM staff_building_assignment WHERE account_id = ?", local.accountId());
    assertThat(data(URL, local).get("rooms")).isEmpty();
  }

  @Test
  @Tag("AC-S1-F05-002-02")
  @Tag("AC-S1-F05-002-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void historiesAreReadFromHousingWithinTheScope() throws Exception {
    Session manager = students.staff(RoleCode.HOUSING_MANAGER);
    Session local = students.staff(RoleCode.ACCOMMODATION_STAFF);
    for (String history : List.of("/rent-history", "/capacity-history")) {
      assertThat(data(URL + history, local).get("entries")).isEmpty();
    }
    inScope(local.accountId(), building);
    String start = hanoi(SINCE, 0).toString();

    for (Session reader : List.of(manager, local)) {
      JsonNode rents = data(URL + "/rent-history?building=" + code, reader);
      assertThat(rents.get("source").asText()).isEqualTo("LIVE");
      assertThat(rents.get("entries")).hasSize(1);
      assertThat(rents.at("/entries/0/monthlyRentVnd").asLong()).isEqualTo(1_000_000L);
      assertThat(rents.at("/entries/0/effectiveFrom").asText()).isEqualTo(start);

      JsonNode beds = data(URL + "/capacity-history?building=" + code, reader);
      assertThat(beds.get("source").asText()).isEqualTo("LIVE");
      assertThat(beds.get("entries")).hasSize(1);
      assertThat(beds.at("/entries/0/beds").asInt()).isEqualTo(2);
      assertThat(beds.at("/entries/0/effectiveFrom").asText()).isEqualTo(start);
    }
  }

  private void assertCounts(UUID place, int reserved, int physical, int free) {
    OccupancyRoomResult result = roomOf(place);
    assertThat(List.of(result.reserved(), result.physical(), result.freeCapacity()))
        .as("reserved, physical, free")
        .containsExactly(reserved, physical, free);
    LocalDate today = LocalDate.ofInstant(clock.instant(), java.time.ZoneOffset.ofHours(7));
    assertThat(result.physical()).isEqualTo(tally(place, "status = 'CHECKED_IN'", null));
    assertThat(result.reserved())
        .isEqualTo(
            tally(place, "status = 'CHECKED_IN'", null)
                + tally(
                    place,
                    "status = 'ALLOCATED' AND ? BETWEEN start_date AND expected_end_date",
                    today));
  }

  private int tally(UUID place, String condition, LocalDate today) {
    String sql = "SELECT count(*) FROM room_assignment WHERE room_id = ? AND " + condition;
    return today == null
        ? jdbc.queryForObject(sql, Integer.class, place)
        : jdbc.queryForObject(sql, Integer.class, place, today);
  }

  private OccupancyReportResult report() {
    return asStaff(staff, () -> occupancy.read(code, null));
  }

  private OccupancyRoomResult roomOf(UUID place) {
    return report().rooms().stream()
        .filter(r -> place.equals(r.roomId()))
        .findFirst()
        .orElseThrow();
  }

  private JsonNode data(String url, Session reader) throws Exception {
    Response response = call(HttpMethod.GET, url, reader, null);
    assertThat(response.status()).isEqualTo(200);
    return response.data();
  }

  private List<String> sourcesInTheContract() throws Exception {
    JsonNode contract =
        OpenApiContractSupport.loadYaml(
            json,
            OpenApiContractSupport.repoPath(
                "specs", "005-occupancy-read-access", "contracts", "occupancy-api.yaml"));
    return contract
        .at(
            "/paths/~1api~1occupancy/get/responses/200/content/application~1json/schema/properties"
                + "/data/properties/source/enum")
        .valueStream()
        .map(JsonNode::asText)
        .toList();
  }

  private String codeOf(UUID id) {
    return jdbc.queryForObject("SELECT code FROM building WHERE id = ?", String.class, id);
  }
}
