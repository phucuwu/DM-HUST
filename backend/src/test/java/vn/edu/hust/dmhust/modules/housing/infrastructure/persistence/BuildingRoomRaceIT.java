package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.hust.dmhust.modules.housing.application.building.command.ManageBuildingsHandler;
import vn.edu.hust.dmhust.modules.housing.application.room.command.ManageRoomsHandler;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.housing.support.HousingWebIT;
import vn.edu.hust.dmhust.modules.housing.support.Race;

/**
 * T040 (FND-29): room creation against the building operations, two threads behind a latch, 20
 * repetitions per pair. Room creation holds the building {@code FOR SHARE}; the building operations
 * hold it {@code FOR UPDATE} and check after the lock (ERD v1 §11).
 */
class BuildingRoomRaceIT extends HousingWebIT {

  private static final int REPETITIONS = 20;

  @Autowired ManageBuildingsHandler buildings;
  @Autowired ManageRoomsHandler rooms;

  private long roomsIn(UUID building) {
    return count("SELECT count(*) FROM room WHERE building_id = ?", building);
  }

  @Test
  @Tag("AC-S1-F04-001-06")
  void roomCreationAgainstSoftDelete() {
    for (int i = 0; i < REPETITIONS; i++) {
      UUID building = fixtures.building(5);
      HousingFixtures.Type type = fixtures.roomType(2, TODAY);
      Race.run(
          () -> rooms.create(building, "1", unique("R"), type.id()),
          () -> buildings.delete(building));
      boolean deleted =
          Boolean.parseBoolean(
              scalar("SELECT is_deleted::text FROM building WHERE id = ?", building));
      assertThat(deleted && roomsIn(building) > 0)
          .as("repetition %d: a room in a deleted building", i)
          .isFalse();
      assertThat(deleted || roomsIn(building) == 1).as("exactly one side won").isTrue();
    }
  }

  @Test
  @Tag("AC-S1-F04-001-06")
  void roomCreationAgainstDeactivation() {
    for (int i = 0; i < REPETITIONS; i++) {
      UUID building = fixtures.building(5);
      HousingFixtures.Type type = fixtures.roomType(2, TODAY);
      Race.run(
          () -> rooms.create(building, "1", unique("R"), type.id()),
          () -> buildings.deactivate(building));
      assertThat(
              count(
                  "SELECT count(*) FROM room r JOIN building b ON b.id = r.building_id"
                      + " WHERE b.id = ? AND b.status = 'INACTIVE' AND r.status <> 'INACTIVE'",
                  building))
          .as("repetition %d: a non-Inactive room in an Inactive building", i)
          .isZero();
    }
  }

  @Test
  @Tag("AC-S1-F04-001-06")
  void roomCreationAboveAFloorCountBeingReduced() {
    for (int i = 0; i < REPETITIONS; i++) {
      UUID building = fixtures.building(10);
      HousingFixtures.Type type = fixtures.roomType(2, TODAY);
      long version = count("SELECT version FROM building WHERE id = ?", building);
      Race.run(
          () -> rooms.create(building, "8", unique("R"), type.id()),
          () -> buildings.edit(building, version, null, null, 5));
      assertThat(
              count(
                  "SELECT count(*) FROM room r JOIN building b ON b.id = r.building_id"
                      + " WHERE b.id = ? AND r.floor::int > b.floor_count",
                  building))
          .as("repetition %d: a room above its building's floor count", i)
          .isZero();
    }
  }
}
