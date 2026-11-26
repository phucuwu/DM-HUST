package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.hust.dmhust.modules.housing.domain.RoomStatus;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.jpa.RoomJpaRepository;
import vn.edu.hust.dmhust.modules.housing.support.HousingWebIT;

/**
 * T067: an Inactive room keeps its row, its associations and its audit trail, all still readable
 * (BR-RM-13, BR-RM-15). Inactive replaces deletion.
 */
class InactiveRoomHistoryIT extends HousingWebIT {

  @Autowired RoomJpaRepository rooms;

  @Test
  @Tag("AC-S1-F04-008-07")
  @Tag("BR-RM-13")
  @Tag("BR-RM-15")
  void anInactiveRoomAndItsHistoryRemainReadable() {
    UUID room =
        room(createBuilding(unique("B"), 5), "2", unique("R"), createRoomType(unique("T"), 3, 1));
    assertThat(roomStatus(room, "UNDER_MAINTENANCE").status()).isEqualTo(200);
    assertThat(roomStatus(room, "INACTIVE").status()).isEqualTo(200);

    assertThat(rooms.findById(room))
        .hasValueSatisfying(r -> assertThat(r.getStatus()).isEqualTo(RoomStatus.INACTIVE));
    assertThat(count("SELECT count(*) FROM room_type_association WHERE room_id = ?", room))
        .isEqualTo(1);
    assertThat(
            jdbc.queryForList(
                "SELECT event_type FROM audit_event WHERE target_id = ? ORDER BY occurred_at,"
                    + " event_type",
                String.class,
                room.toString()))
        .containsExactlyInAnyOrder("ROOM_CREATED", "ROOM_STATUS_CHANGED", "ROOM_STATUS_CHANGED");
  }
}
