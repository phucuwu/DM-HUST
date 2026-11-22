package vn.edu.hust.dmhust.modules.housing.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import vn.edu.hust.dmhust.modules.housing.support.HousingWebIT;

/** T038: POST /api/rooms (PR-RM-01; contracts/housing-api.md §Rooms). */
class CreateRoomApiIT extends HousingWebIT {

  private long roomsIn(UUID building) {
    return count("SELECT count(*) FROM room WHERE building_id = ?", building);
  }

  private String body(UUID building, String floor, String number, UUID type, String extra) {
    return "{\"buildingId\":\""
        + building
        + "\",\"floor\":\""
        + floor
        + "\",\"roomNumber\":\""
        + number
        + "\",\"roomTypeId\":\""
        + type
        + "\""
        + extra
        + "}";
  }

  @Test
  @Tag("AC-S1-F04-006-01")
  @Tag("BR-RM-02")
  @Tag("BR-RM-03")
  @Tag("BR-RM-38")
  @Tag("BR-RM-39")
  @Tag("BR-RT-19")
  void aRoomIsCreatedAvailableWithItsInitialAssociationToTheLatestVersion() {
    UUID building = createBuilding(unique("B"), 5);
    UUID type = createRoomType(unique("T"), 4, 1_000_000);

    Response created = createRoom(building, "3", "A101", type);

    assertThat(created.status()).isEqualTo(201);
    UUID room = created.id();
    assertThat(created.data().get("status").asText()).isEqualTo("AVAILABLE");
    assertThat(created.data().get("bedCapacity").asInt()).isEqualTo(4);
    assertThat(created.data().get("monthlyRent").asLong()).isEqualTo(1_000_000);
    assertThat(created.data().get("capacityVersion").asInt()).isEqualTo(1);
    assertThat(created.data().get("floor").asText()).isEqualTo("3");
    assertThat(
            jdbc.queryForList(
                "SELECT a.effective_from || ':' || v.version_number FROM room_type_association a"
                    + " JOIN room_type_capacity_version v ON v.id = a.capacity_version_id"
                    + " WHERE a.room_id = ? AND a.room_type_id = ?",
                String.class,
                room,
                type))
        .containsExactly(TODAY + ":1");
    assertThat(audit("ROOM_CREATED", room)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S1-F04-006-02")
  @Tag("BR-RM-03")
  void aRoomNumberIsUniqueWithinItsBuildingOnly() {
    UUID b1 = createBuilding(unique("B"), 5);
    UUID b2 = createBuilding(unique("B"), 5);
    UUID type = createRoomType(unique("T"), 2, 1);
    room(b1, "1", "A101", type);

    Response duplicate = createRoom(b1, "2", "A101", type);
    assertThat(duplicate.status()).isEqualTo(409);
    assertThat(duplicate.errorCode()).isEqualTo("ROOM_NUMBER_TAKEN");
    assertThat(createRoom(b2, "1", "A101", type).status()).isEqualTo(201);
    assertThat(roomsIn(b1)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S1-F04-006-03")
  @Tag("BR-RM-03")
  void aRoomNumberIsUniqueIgnoringCase() {
    UUID building = createBuilding(unique("B"), 5);
    UUID type = createRoomType(unique("T"), 2, 1);
    room(building, "1", "A101", type);

    Response lower = createRoom(building, "1", "a101", type);
    assertThat(lower.status()).isEqualTo(409);
    assertThat(lower.errorCode()).isEqualTo("ROOM_NUMBER_TAKEN");
  }

  @Test
  @Tag("AC-S1-F04-006-04")
  @Tag("BR-RM-39")
  @Tag("BR-RM-47")
  @Tag("BR-RT-09")
  @Tag("BR-RT-11")
  void capacityAndRentOverridesAreRefusedNeverIgnored() {
    UUID building = createBuilding(unique("B"), 5);
    UUID type = createRoomType(unique("T"), 4, 1_000_000);

    for (String field : List.of("bedCapacity", "capacity", "monthlyRent", "rent")) {
      Response refused =
          post("/api/rooms", body(building, "1", unique("R"), type, ",\"" + field + "\":9"));
      assertThat(refused.status()).as(field).isEqualTo(400);
      assertThat(refused.detailFields()).as(field).containsExactly(field);
      assertThat(refused.detailCodes()).as(field).containsExactly("FIELD_NOT_EDITABLE");
    }
    Response misspelled =
        post("/api/rooms", body(building, "1", unique("R"), type, ",\"bed_capacity\":9"));
    assertThat(misspelled.status()).isEqualTo(400);
    assertThat(misspelled.detailCodes()).containsExactly("UNKNOWN_FIELD");
    assertThat(roomsIn(building)).isZero();
  }

  @Test
  @Tag("AC-S1-F04-006-05")
  @Tag("BR-RM-52")
  @Tag("BR-RT-34")
  void anInactiveOrUnknownTypeIsRefused() {
    UUID building = createBuilding(unique("B"), 5);
    UUID type = createRoomType(unique("T"), 2, 1);
    post("/api/room-types/" + type + "/deactivate", null);

    Response inactive = createRoom(building, "1", unique("R"), type);
    assertThat(inactive.status()).isEqualTo(409);
    assertThat(inactive.errorCode()).isEqualTo("ROOM_TYPE_INACTIVE");

    Response unknown = createRoom(building, "1", unique("R"), UUID.randomUUID());
    assertThat(unknown.status()).isEqualTo(400);
    assertThat(unknown.detailFields()).containsExactly("roomTypeId");
    assertThat(unknown.detailCodes()).containsExactly("REFERENCE_NOT_FOUND");
    assertThat(roomsIn(building)).isZero();
  }

  @Test
  @Tag("AC-S1-F04-006-06")
  @Tag("BR-RM-02")
  void theFloorAndTheBuildingAreChecked() {
    UUID b1 = createBuilding(unique("B"), 3);
    UUID b2 = createBuilding(unique("B"), 10);
    UUID type = createRoomType(unique("T"), 2, 1);

    Response above = createRoom(b1, "8", unique("R"), type);
    assertThat(above.status()).isEqualTo(400);
    assertThat(above.detailCodes()).containsExactly("FLOOR_OUT_OF_RANGE");
    assertThat(createRoom(b1, "4", unique("R"), type).detailCodes())
        .containsExactly("FLOOR_OUT_OF_RANGE");
    for (String bad : List.of("0", "01", "Hầm")) {
      Response malformed = createRoom(b1, bad, unique("R"), type);
      assertThat(malformed.status()).as(bad).isEqualTo(400);
      assertThat(malformed.detailFields()).as(bad).containsExactly("floor");
    }
    assertThat(createRoom(b2, "8", unique("R"), type).status()).isEqualTo(201);

    UUID inactive = createBuilding(unique("B"), 5);
    post("/api/buildings/" + inactive + "/deactivate", null);
    Response inInactive = createRoom(inactive, "1", unique("R"), type);
    assertThat(inInactive.status()).isEqualTo(409);
    assertThat(inInactive.errorCode()).isEqualTo("BUILDING_INACTIVE");

    UUID deleted = createBuilding(unique("B"), 5);
    asManager(HttpMethod.DELETE, "/api/buildings/" + deleted, null);
    Response inDeleted = createRoom(deleted, "1", unique("R"), type);
    assertThat(inDeleted.status()).isEqualTo(400);
    assertThat(inDeleted.detailFields()).containsExactly("buildingId");
    assertThat(inDeleted.detailCodes()).containsExactly("REFERENCE_NOT_FOUND");
    assertThat(roomsIn(b1) + roomsIn(inactive) + roomsIn(deleted)).isZero();
  }

  @Test
  @Tag("AC-S1-F04-006-08")
  @Tag("BR-RM-39")
  @Tag("BR-RT-09")
  @Tag("BR-RT-11")
  void theRoomStoresNoCapacityOrRentAndDerivesThemFromItsType() {
    UUID building = createBuilding(unique("B"), 5);
    UUID type = createRoomType(unique("T"), 6, 1_250_000);
    UUID room = room(building, "2", unique("R"), type);

    List<String> columns =
        jdbc.queryForList(
            "SELECT column_name FROM information_schema.columns WHERE table_name = 'room'",
            String.class);
    assertThat(columns)
        .noneMatch(c -> c.contains("capacity") || c.contains("bed") || c.contains("rent"));
    assertThat(
            count(
                "SELECT v.bed_capacity FROM room_type_association a JOIN"
                    + " room_type_capacity_version v ON v.id = a.capacity_version_id"
                    + " WHERE a.room_id = ?",
                room))
        .isEqualTo(6);
    assertThat(
            count(
                "SELECT p.monthly_rent FROM room_type_association a JOIN room_type_rent_price p"
                    + " ON p.room_type_id = a.room_type_id WHERE a.room_id = ?",
                room))
        .isEqualTo(1_250_000);
  }

  @Test
  @Tag("AC-S1-F04-006-09")
  void roomNumberAndFloorLengthsAreCheckedAfterTrimming() {
    UUID building = createBuilding(unique("B"), 5);
    UUID type = createRoomType(unique("T"), 2, 1);

    String number20 = unique("N");
    assertThat(createRoom(building, "1", number20, type).status()).isEqualTo(201);
    Response tooLong = createRoom(building, "1", number20 + "x", type);
    assertThat(tooLong.status()).isEqualTo(400);
    assertThat(tooLong.detailFields()).contains("roomNumber");
    Response floorTooLong = createRoom(building, "1".repeat(21), unique("R"), type);
    assertThat(floorTooLong.status()).isEqualTo(400);
    assertThat(floorTooLong.detailFields()).contains("floor");

    room(building, "1", "A101", type);
    Response padded = createRoom(building, "1", " a101 ", type);
    assertThat(padded.status()).isEqualTo(409);
    assertThat(padded.errorCode()).isEqualTo("ROOM_NUMBER_TAKEN");
  }
}
