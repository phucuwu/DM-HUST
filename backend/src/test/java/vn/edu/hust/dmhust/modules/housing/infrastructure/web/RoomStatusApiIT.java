package vn.edu.hust.dmhust.modules.housing.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.housing.support.HousingWebIT;

/**
 * T046: POST /api/rooms/{roomId}/status (PR-RM-03; data-model.md §3). Reservation rows are
 * fixtures: no Sprint 1 operation writes one (S4-3).
 */
class RoomStatusApiIT extends HousingWebIT {

  private UUID newRoom(int capacity) {
    return room(
        createBuilding(unique("B"), 5),
        "1",
        unique("R"),
        createRoomType(unique("T"), capacity, 900_000));
  }

  private String status(UUID room) {
    return scalar("SELECT status FROM room WHERE id = ?", room);
  }

  @Test
  @Tag("AC-S1-F04-008-01")
  @Tag("BR-RM-08")
  @Tag("BR-RM-09")
  @Tag("BR-RM-38")
  void anAvailableRoomWithAResidentGoesUnderMaintenance_fixture() {
    UUID room = newRoom(2);
    UUID resident =
        fixtures.assignment(room, "CHECKED_IN", TODAY.minusMonths(1), TODAY.plusMonths(4));

    Response changed = roomStatus(room, "UNDER_MAINTENANCE");
    assertThat(changed.status()).isEqualTo(200);
    assertThat(changed.data().get("status").asText()).isEqualTo("UNDER_MAINTENANCE");
    assertThat(audit("ROOM_STATUS_CHANGED", room)).isEqualTo(1);
    assertThat(scalar("SELECT status FROM room_assignment WHERE id = ?", resident))
        .isEqualTo("CHECKED_IN");
  }

  @Test
  @Tag("AC-S1-F04-008-02")
  @Tag("BR-RM-06")
  @Tag("BR-RM-49")
  void currentOrFutureReservationsBlockInactive_fixture() {
    UUID future = newRoom(2);
    fixtures.assignment(future, "ALLOCATED", TODAY.plusMonths(1), null);
    Response refused = roomStatus(future, "INACTIVE");
    assertThat(refused.status()).isEqualTo(409);
    assertThat(refused.errorCode()).isEqualTo("ROOM_HAS_RESERVATIONS");
    assertThat(status(future)).isEqualTo("AVAILABLE");

    UUID maintained = newRoom(2);
    fixtures.assignment(maintained, "CHECKED_IN", TODAY.minusDays(10), TODAY.plusDays(20));
    assertThat(roomStatus(maintained, "UNDER_MAINTENANCE").status()).isEqualTo(200);
    assertThat(roomStatus(maintained, "INACTIVE").errorCode()).isEqualTo("ROOM_HAS_RESERVATIONS");

    UUID free = newRoom(2);
    fixtures.assignment(free, "CHECKED_OUT", TODAY.minusMonths(3), TODAY.minusMonths(1));
    fixtures.assignment(free, "CANCELLED", TODAY.plusDays(3), null);
    assertThat(roomStatus(free, "INACTIVE").status()).isEqualTo(200);
    UUID fromMaintenance = newRoom(2);
    roomStatus(fromMaintenance, "UNDER_MAINTENANCE");
    assertThat(roomStatus(fromMaintenance, "INACTIVE").status()).isEqualTo(200);
  }

  @Test
  @Tag("AC-S1-F04-008-03")
  @Tag("BR-RM-50")
  @Tag("BR-RM-51")
  void availableNeedsCompletedMaintenance() {
    UUID maintained = newRoom(2);
    roomStatus(maintained, "UNDER_MAINTENANCE");
    Response fromMaintenance = roomStatus(maintained, "AVAILABLE");
    assertThat(fromMaintenance.status()).isEqualTo(409);
    assertThat(fromMaintenance.errorCode()).isEqualTo("MAINTENANCE_COMPLETION_REQUIRED");

    UUID inactive = newRoom(2);
    roomStatus(inactive, "INACTIVE");
    assertThat(roomStatus(inactive, "AVAILABLE").errorCode())
        .isEqualTo("MAINTENANCE_COMPLETION_REQUIRED");
    assertThat(status(inactive)).isEqualTo("INACTIVE");
  }

  @Test
  @Tag("AC-S1-F04-008-04")
  @Tag("BR-RM-38")
  void noRoomLeavesInactiveWhileItsBuildingIsInactive() {
    UUID building = createBuilding(unique("B"), 5);
    UUID type = createRoomType(unique("T"), 2, 1);
    UUID room = room(building, "1", unique("R"), type);
    roomStatus(room, "INACTIVE");
    assertThat(roomStatus(room, "UNDER_MAINTENANCE").status()).isEqualTo(200);
    roomStatus(room, "INACTIVE");

    post("/api/buildings/" + building + "/deactivate", null);
    for (String target : new String[] {"UNDER_MAINTENANCE", "AVAILABLE"}) {
      Response refused = roomStatus(room, target);
      assertThat(refused.status()).as(target).isEqualTo(409);
      assertThat(refused.errorCode()).as(target).isEqualTo("BUILDING_INACTIVE");
    }
    assertThat(status(room)).isEqualTo("INACTIVE");
  }

  @Test
  @Tag("AC-S1-F04-008-05")
  @Tag("BR-RM-38")
  void theCurrentStatusAgainIsANoOpWithoutAudit() {
    UUID room = newRoom(2);
    Response same = roomStatus(room, "AVAILABLE");
    assertThat(same.status()).isEqualTo(200);
    assertThat(same.body().get("message").asText()).isEqualTo("No change");
    assertThat(audit("ROOM_STATUS_CHANGED", room)).isZero();
  }

  @Test
  @Tag("AC-S1-F04-008-08")
  @Tag("BR-RM-01")
  @Tag("BR-RM-40")
  void aFullRoomStaysAvailable_fixture() {
    UUID building = createBuilding(unique("B"), 5);
    UUID type = createRoomType(unique("T"), 2, 1);
    UUID full = room(building, "1", unique("R"), type);
    UUID neighbour = room(building, "1", unique("R"), type);
    fixtures.assignment(full, "ALLOCATED", TODAY.minusDays(5), TODAY.plusMonths(3));
    fixtures.assignment(full, "ALLOCATED", TODAY, TODAY.plusMonths(3));

    assertThat(status(full)).isEqualTo("AVAILABLE");
    assertThat(roomStatus(neighbour, "UNDER_MAINTENANCE").status()).isEqualTo(200);
    assertThat(status(full)).isEqualTo("AVAILABLE");
    assertThat(audit("ROOM_STATUS_CHANGED", full)).isZero();
  }

  @Test
  @Tag("AC-S1-F04-008-09")
  void anUnknownOrMissingStatusIs400() {
    UUID room = newRoom(2);
    Response closed = roomStatus(room, "CLOSED");
    assertThat(closed.status()).isEqualTo(400);
    assertThat(closed.errorCode()).isEqualTo("VALIDATION_FAILED");
    Response missing = post("/api/rooms/" + room + "/status", "{}");
    assertThat(missing.status()).isEqualTo(400);
    assertThat(missing.detailFields()).contains("status");
    assertThat(status(room)).isEqualTo("AVAILABLE");
  }

  @Test
  @Tag("AC-S1-F04-008-10")
  @Tag("BR-RM-06")
  @Tag("BR-RM-49")
  void aPastNoShowDoesNotBlockInactive_fixture() {
    UUID room = newRoom(2);
    fixtures.assignment(room, "ALLOCATED", TODAY.minusMonths(2), TODAY.minusDays(1));
    assertThat(roomStatus(room, "INACTIVE").status()).isEqualTo(200);
    assertThat(status(room)).isEqualTo("INACTIVE");
  }

  @Test
  @Tag("AC-S1-F04-008-11")
  @Tag("BR-RM-06")
  @Tag("BR-RM-49")
  void anOverstayingResidentBlocksInactive_fixture() {
    UUID room = newRoom(2);
    fixtures.assignment(room, "CHECKED_IN", TODAY.minusMonths(6), TODAY.minusDays(3));
    Response refused = roomStatus(room, "INACTIVE");
    assertThat(refused.status()).isEqualTo(409);
    assertThat(refused.errorCode()).isEqualTo("ROOM_HAS_RESERVATIONS");
  }
}
