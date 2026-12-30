package vn.edu.hust.dmhust.modules.housing.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.hust.dmhust.modules.accommodation.support.AccommodationIT;
import vn.edu.hust.dmhust.modules.housing.contract.RoomInventoryQuery;
import vn.edu.hust.dmhust.modules.housing.contract.RoomInventoryQuery.InventoryRoom;
import vn.edu.hust.dmhust.modules.housing.contract.RoomInventoryQuery.RoomBeds;
import vn.edu.hust.dmhust.modules.housing.contract.RoomInventoryQuery.RoomRent;
import vn.edu.hust.dmhust.modules.housing.contract.RoomInventoryQuery.Selection;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures.Type;

/** S2-F14 C-18: the housing half, rooms with their type, beds and rent for the dashboard. */
class RoomInventoryQueryIT extends AccommodationIT {

  private static final LocalDate SINCE = LocalDate.of(2026, 1, 1);
  private static final LocalDate MAR_1 = LocalDate.of(2026, 3, 1);
  private static final LocalDate JUN_1 = LocalDate.of(2026, 6, 1);
  private static final LocalDate SEP_1 = LocalDate.of(2026, 9, 1);

  @Autowired private RoomInventoryQuery inventory;

  private HousingFixtures housing;
  private String code;
  private UUID building;
  private String small;
  private String large;
  private Type two;
  private Type four;

  @BeforeEach
  void setUp() {
    housing = fixtures.housing();
    code = HousingFixtures.unique("B");
    building = housing.building(code, 12, "ACTIVE");
    small = HousingFixtures.unique("S");
    large = HousingFixtures.unique("L");
    two = housing.roomType(small, 2, 500_000L, "ACTIVE", SINCE);
    four = housing.roomType(large, 4, 300_000L, "INACTIVE", SINCE);
  }

  @Test
  void roomsCarryTheTypeAndBedsOfTheDayInNumericFloorOrder() {
    UUID high = housing.room(building, "10", "1001", two, "AVAILABLE", SINCE);
    UUID low = housing.room(building, "9", "901", two, "UNDER_MAINTENANCE", SINCE);
    housing.association(low, four, JUN_1);
    UUID untyped = housing.room(building, "11", "1101", two, "INACTIVE", SEP_1);
    Selection here = Selection.campus(code);

    assertThat(inventory.rooms(here, null, JUN_1.minusDays(1)))
        .containsExactly(
            new InventoryRoom(low, code, 9, "901", "UNDER_MAINTENANCE", small, "ACTIVE", 2),
            new InventoryRoom(high, code, 10, "1001", "AVAILABLE", small, "ACTIVE", 2),
            new InventoryRoom(untyped, code, 11, "1101", "INACTIVE", null, null, null));
    assertThat(inventory.rooms(here, "UNDER_MAINTENANCE", JUN_1))
        .containsExactly(
            new InventoryRoom(low, code, 9, "901", "UNDER_MAINTENANCE", large, "INACTIVE", 4));
  }

  @Test
  void aSelectionLimitsEveryListToItsBuildings() {
    UUID mine = housing.room(building, "3", two, SINCE);
    String otherCode = HousingFixtures.unique("B");
    UUID other = housing.building(otherCode, 5, "ACTIVE");
    UUID theirs = housing.room(other, "3", two, SINCE);
    Set<UUID> one = Set.of(building);

    assertThat(ids(Selection.within(one, null))).containsExactly(mine);
    assertThat(ids(Selection.within(one, otherCode))).isEmpty();
    assertThat(ids(Selection.within(Set.of(building, other), otherCode))).containsExactly(theirs);
    assertThat(ids(Selection.campus(null))).contains(mine, theirs);
    assertThat(inventory.beds(Selection.within(one, null)))
        .extracting(RoomBeds::building)
        .containsExactly(code);
    assertThat(inventory.rents(Selection.within(one, null)))
        .extracting(RoomRent::building)
        .containsExactly(code);

    Selection none = Selection.within(Set.of(), null);
    assertThat(ids(none)).isEmpty();
    assertThat(inventory.beds(none)).isEmpty();
    assertThat(inventory.rents(none)).isEmpty();
  }

  @Test
  void aDeletedBuildingHasNoRooms() {
    housing.room(building, "3", "301", two, "INACTIVE", SINCE);
    jdbc.update(
        "UPDATE building SET status = 'INACTIVE', is_deleted = true, deleted_at = now()"
            + " WHERE id = ?",
        building);

    assertThat(ids(Selection.campus(code))).isEmpty();
    assertThat(inventory.beds(Selection.campus(code))).isEmpty();
    assertThat(inventory.rents(Selection.campus(code))).isEmpty();
  }

  @Test
  void historiesFollowTheTypeOfTheRoomAndIncludeWhatIsScheduled() {
    UUID room = housing.room(building, "3", "301", two, "AVAILABLE", SINCE);
    // The same type with three beds: a new number of beds, but no new rent.
    housing.association(room, revised(two, 3), MAR_1);
    housing.association(room, four, SEP_1);
    price(two, 550_000L, JUN_1);
    price(two, 999_000L, SEP_1);
    price(four, 320_000L, LocalDate.of(2030, 1, 1));

    assertThat(inventory.beds(Selection.campus(code)))
        .extracting(RoomBeds::roomType, RoomBeds::effectiveFrom, RoomBeds::beds)
        .containsExactly(tuple(small, SINCE, 2), tuple(small, MAR_1, 3), tuple(large, SEP_1, 4));
    assertThat(inventory.rents(Selection.campus(code)))
        .extracting(RoomRent::roomType, RoomRent::effectiveFrom, RoomRent::monthlyRent)
        .containsExactly(
            tuple(small, SINCE, 500_000L),
            tuple(small, JUN_1, 550_000L),
            tuple(large, SEP_1, 300_000L),
            tuple(large, LocalDate.of(2030, 1, 1), 320_000L));
  }

  private List<UUID> ids(Selection selection) {
    return inventory.rooms(selection, null, JUN_1).stream().map(InventoryRoom::roomId).toList();
  }

  private Type revised(Type type, int beds) {
    UUID version = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO room_type_capacity_version (id, room_type_id, version_number, bed_capacity,"
            + " created_at) VALUES (?, ?, 2, ?, now())",
        version,
        type.id(),
        beds);
    return new Type(type.id(), version);
  }

  private void price(Type type, long monthlyRent, LocalDate from) {
    jdbc.update(
        "INSERT INTO room_type_rent_price (id, room_type_id, monthly_rent, effective_from,"
            + " created_at) VALUES (?, ?, ?, ?, now())",
        UUID.randomUUID(),
        type.id(),
        monthlyRent,
        from);
  }
}
