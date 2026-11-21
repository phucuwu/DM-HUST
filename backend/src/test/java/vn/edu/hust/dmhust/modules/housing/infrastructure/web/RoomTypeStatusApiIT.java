package vn.edu.hust.dmhust.modules.housing.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.housing.support.HousingWebIT;

/** T060: deactivate and reactivate a room type (PR-RT-05; BR-RT-21 to 23). */
class RoomTypeStatusApiIT extends HousingWebIT {

  @Test
  @Tag("AC-S1-F04-005-01")
  @Tag("BR-RT-21")
  @Tag("BR-RT-22")
  @Tag("BR-RT-34")
  void deactivationKeepsExistingRoomsAndBlocksNewOnes_fixture() {
    UUID type = createRoomType(unique("D"), 2, 800_000);
    UUID building = createBuilding(unique("B"), 5);
    UUID room = room(building, "1", unique("R"), type);
    UUID assignment = fixtures.assignment(room, "ALLOCATED", TODAY, TODAY.plusMonths(5));
    String associationBefore =
        scalar(
            "SELECT room_type_id || ':' || capacity_version_id FROM room_type_association"
                + " WHERE room_id = ?",
            room);

    Response deactivated = post("/api/room-types/" + type + "/deactivate", null);
    assertThat(deactivated.status()).isEqualTo(200);
    assertThat(deactivated.data().get("status").asText()).isEqualTo("INACTIVE");
    assertThat(audit("ROOM_TYPE_DEACTIVATED", type)).isEqualTo(1);

    assertThat(
            scalar(
                "SELECT room_type_id || ':' || capacity_version_id FROM"
                    + " room_type_association WHERE room_id = ?",
                room))
        .isEqualTo(associationBefore);
    assertThat(scalar("SELECT status FROM room WHERE id = ?", room)).isEqualTo("AVAILABLE");
    assertThat(scalar("SELECT status FROM room_assignment WHERE id = ?", assignment))
        .isEqualTo("ALLOCATED");

    Response newRoom = createRoom(building, "1", unique("R"), type);
    assertThat(newRoom.status()).isEqualTo(409);
    assertThat(newRoom.errorCode()).isEqualTo("ROOM_TYPE_INACTIVE");
  }

  @Test
  @Tag("AC-S1-F04-005-02")
  @Tag("BR-RT-23")
  @Tag("BR-RT-10")
  void aPendingIncomingAssociationBlocksDeactivationAndLeavesARejectedAuditRow_fixture() {
    UUID target = createRoomType(unique("P"), 4, 1_000_000);
    UUID version =
        UUID.fromString(
            scalar(
                "SELECT id::text FROM room_type_capacity_version WHERE room_type_id = ?", target));
    HousingFixtures.Type other = fixtures.roomType(2, TODAY);
    UUID room = fixtures.room(fixtures.building(5), "1", other, TODAY);
    // Fixture, Sprint 1 guard only (S4-3): a reassignment effective next month.
    fixtures.association(room, new HousingFixtures.Type(target, version), TODAY.plusMonths(1));

    Response refused = post("/api/room-types/" + target + "/deactivate", null);
    assertThat(refused.status()).isEqualTo(409);
    assertThat(refused.errorCode()).isEqualTo("ROOM_TYPE_HAS_PENDING_REASSIGNMENT");
    assertThat(scalar("SELECT status FROM room_type WHERE id = ?", target)).isEqualTo("ACTIVE");
    assertThat(rejectedAudit("ROOM_TYPE_DEACTIVATED", target)).isEqualTo(1);
    assertThat(audit("ROOM_TYPE_DEACTIVATED", target)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S1-F04-005-03")
  @Tag("BR-RT-21")
  void reactivationRestoresActive() {
    UUID type = createRoomType(unique("R"), 2, 1);
    post("/api/room-types/" + type + "/deactivate", null);
    Response reactivated = post("/api/room-types/" + type + "/reactivate", null);
    assertThat(reactivated.status()).isEqualTo(200);
    assertThat(reactivated.data().get("status").asText()).isEqualTo("ACTIVE");
    assertThat(audit("ROOM_TYPE_REACTIVATED", type)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S1-F04-005-04")
  @Tag("BR-RT-21")
  void deactivatingAnInactiveTypeIsANoOp() {
    UUID type = createRoomType(unique("N"), 2, 1);
    post("/api/room-types/" + type + "/deactivate", null);
    Response again = post("/api/room-types/" + type + "/deactivate", null);
    assertThat(again.status()).isEqualTo(200);
    assertThat(again.body().get("message").asText()).isEqualTo("No change");
    assertThat(audit("ROOM_TYPE_DEACTIVATED", type)).isEqualTo(1);
  }
}
