package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.hust.dmhust.modules.housing.application.room.command.ManageRoomsHandler;
import vn.edu.hust.dmhust.modules.housing.application.roomtype.command.ManageRoomTypesHandler;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.housing.support.HousingWebIT;
import vn.edu.hust.dmhust.modules.housing.support.Race;

/**
 * T058 (FND-28): a capacity revision against room creation with the same type, 20 repetitions.
 * Either the revision is refused because the type is now in use, or the room is created on the new
 * version; never a room on a superseded version (BR-RT-19).
 */
class CapacityRevisionRaceIT extends HousingWebIT {

  @Autowired ManageRoomTypesHandler types;
  @Autowired ManageRoomsHandler rooms;

  @Test
  @Tag("AC-S1-F04-004-04")
  @Tag("BR-RT-18")
  @Tag("BR-RT-19")
  void noRoomIsCreatedOnASupersededVersion() {
    int revised = 0;
    int created = 0;
    for (int i = 0; i < 20; i++) {
      UUID building = fixtures.building(5);
      HousingFixtures.Type type = fixtures.roomType(2, TODAY);
      Race.run(
          () -> rooms.create(building, "1", unique("R"), type.id()),
          () -> types.reviseCapacity(type.id(), 3));
      assertThat(
              count(
                  "SELECT count(*) FROM room_type_association a JOIN room_type_capacity_version v"
                      + " ON v.id = a.capacity_version_id WHERE a.room_type_id = ?"
                      + " AND v.version_number < (SELECT max(w.version_number)"
                      + " FROM room_type_capacity_version w WHERE w.room_type_id = ?)",
                  type.id(),
                  type.id()))
          .as("repetition %d: an association on a superseded capacity version", i)
          .isZero();
      revised +=
          (int)
              count(
                  "SELECT count(*) - 1 FROM room_type_capacity_version WHERE room_type_id = ?",
                  type.id());
      created += (int) count("SELECT count(*) FROM room WHERE building_id = ?", building);
    }
    assertThat(created).as("room creation never fails for this race").isEqualTo(20);
    assertThat(revised).as("revisions that won the race").isBetween(0, 20);
  }
}
