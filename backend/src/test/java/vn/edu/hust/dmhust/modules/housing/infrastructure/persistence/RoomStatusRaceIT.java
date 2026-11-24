package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.hust.dmhust.modules.housing.application.building.command.ManageBuildingsHandler;
import vn.edu.hust.dmhust.modules.housing.application.room.command.ManageRoomsHandler;
import vn.edu.hust.dmhust.modules.housing.domain.RoomStatus;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.housing.support.HousingWebIT;
import vn.edu.hust.dmhust.modules.housing.support.Race;

/**
 * T048 (BQ-18): a room leaving Inactive against its building's deactivation, 20 repetitions. The
 * status change holds the building {@code FOR SHARE}, so it either sees the building Inactive or
 * blocks the deactivation's check.
 */
class RoomStatusRaceIT extends HousingWebIT {

  @Autowired ManageBuildingsHandler buildings;
  @Autowired ManageRoomsHandler rooms;

  @Test
  @Tag("AC-S1-F04-008-04")
  @Tag("BR-RM-38")
  void aRoomNeverLeavesInactiveInAnInactiveBuilding() {
    for (int i = 0; i < 20; i++) {
      UUID building = fixtures.building(5);
      HousingFixtures.Type type = fixtures.roomType(2, TODAY);
      UUID room = fixtures.room(building, "1", unique("R"), type, "INACTIVE", TODAY);
      Race.run(
          () -> rooms.changeStatus(room, RoomStatus.UNDER_MAINTENANCE),
          () -> buildings.deactivate(building));
      String building_ = scalar("SELECT status FROM building WHERE id = ?", building);
      String room_ = scalar("SELECT status FROM room WHERE id = ?", room);
      assertThat(building_.equals("INACTIVE") && !room_.equals("INACTIVE"))
          .as("repetition %d: room %s in a building %s", i, room_, building_)
          .isFalse();
      assertThat(building_.equals("INACTIVE") || room_.equals("UNDER_MAINTENANCE"))
          .as("exactly one side won")
          .isTrue();
    }
  }
}
