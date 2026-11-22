package vn.edu.hust.dmhust.modules.housing.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.housing.support.HousingWebIT;

/** T063: PATCH /api/rooms/{roomId}, the room number only (PR-RM-02). */
class UpdateRoomApiIT extends HousingWebIT {

  private long version(UUID room) {
    return count("SELECT version FROM room WHERE id = ?", room);
  }

  private String snapshot(UUID room) {
    return scalar(
        "SELECT building_id || floor || room_number || status || version FROM room WHERE id = ?",
        room);
  }

  @Test
  @Tag("AC-S1-F04-007-01")
  @Tag("BR-RM-03")
  @Tag("BR-RM-38")
  void theNumberChangesWhenFreeInTheBuildingWithAnAuditRow() {
    UUID building = createBuilding(unique("B"), 5);
    UUID type = createRoomType(unique("T"), 2, 1);
    UUID room = room(building, "1", "A101", type);
    room(building, "1", "A102", type);

    Response renamed =
        patch("/api/rooms/" + room, "{\"version\":" + version(room) + ",\"roomNumber\":\"A201\"}");
    assertThat(renamed.status()).isEqualTo(200);
    assertThat(renamed.data().get("roomNumber").asText()).isEqualTo("A201");
    assertThat(audit("ROOM_UPDATED", room)).isEqualTo(1);
    assertThat(
            scalar(
                "SELECT old_values->>'roomNumber' || '>' || (new_values->>'roomNumber')"
                    + " FROM audit_event WHERE event_type = 'ROOM_UPDATED' AND target_id = ?",
                room.toString()))
        .isEqualTo("A101>A201");

    Response taken =
        patch(
            "/api/rooms/" + room,
            "{\"version\":" + renamed.version() + ",\"roomNumber\":\"a102\"}");
    assertThat(taken.status()).isEqualTo(409);
    assertThat(taken.errorCode()).isEqualTo("ROOM_NUMBER_TAKEN");
  }

  @Test
  @Tag("AC-S1-F04-007-05")
  void staleVersionNullAndOverlongNumbersAreRefused() {
    UUID building = createBuilding(unique("B"), 5);
    UUID room = room(building, "1", unique("R"), createRoomType(unique("T"), 2, 1));
    long v0 = version(room);
    Response first = patch("/api/rooms/" + room, "{\"version\":" + v0 + ",\"roomNumber\":\"X1\"}");
    assertThat(first.status()).isEqualTo(200);

    Response stale = patch("/api/rooms/" + room, "{\"version\":" + v0 + ",\"roomNumber\":\"X2\"}");
    assertThat(stale.status()).isEqualTo(409);
    assertThat(stale.errorCode()).isEqualTo("VERSION_CONFLICT");

    String before = snapshot(room);
    Response nulled =
        patch("/api/rooms/" + room, "{\"version\":" + first.version() + ",\"roomNumber\":null}");
    assertThat(nulled.status()).isEqualTo(400);
    assertThat(nulled.detailFields()).contains("roomNumber");
    Response tooLong =
        patch(
            "/api/rooms/" + room,
            "{\"version\":" + first.version() + ",\"roomNumber\":\"" + "r".repeat(21) + "\"}");
    assertThat(tooLong.status()).isEqualTo(400);
    assertThat(tooLong.detailFields()).contains("roomNumber");
    assertThat(snapshot(room)).isEqualTo(before);
  }

  @Test
  @Tag("AC-S1-F04-007-02")
  @Tag("BR-RM-35")
  void buildingAndFloorAreNotEditable() {
    UUID building = createBuilding(unique("B"), 5);
    UUID room = room(building, "1", unique("R"), createRoomType(unique("T"), 2, 1));
    String before = snapshot(room);
    for (String field :
        List.of("\"buildingId\":\"" + UUID.randomUUID() + "\"", "\"floor\":\"2\"")) {
      Response refused =
          patch("/api/rooms/" + room, "{\"version\":" + version(room) + "," + field + "}");
      assertThat(refused.status()).as(field).isEqualTo(400);
      assertThat(refused.detailCodes()).as(field).containsExactly("FIELD_NOT_EDITABLE");
    }
    assertThat(snapshot(room)).isEqualTo(before);
  }

  @Test
  @Tag("AC-S1-F04-007-03")
  @Tag("BR-RM-39")
  @Tag("BR-RM-42")
  void capacityRentTypeAndStatusAreNotEditableHere() {
    UUID building = createBuilding(unique("B"), 5);
    UUID room = room(building, "1", unique("R"), createRoomType(unique("T"), 2, 1));
    String before = snapshot(room);
    for (String field :
        List.of("bedCapacity", "capacity", "monthlyRent", "rent", "roomTypeId", "status")) {
      Response refused =
          patch(
              "/api/rooms/" + room, "{\"version\":" + version(room) + ",\"" + field + "\":\"x\"}");
      assertThat(refused.status()).as(field).isEqualTo(400);
      assertThat(refused.detailFields()).as(field).containsExactly(field);
      assertThat(refused.detailCodes()).as(field).containsExactly("FIELD_NOT_EDITABLE");
    }
    assertThat(snapshot(room)).isEqualTo(before);
    assertThat(audit("ROOM_UPDATED", room)).isZero();
  }
}
