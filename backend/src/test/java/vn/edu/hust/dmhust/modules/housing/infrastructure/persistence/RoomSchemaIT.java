package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.BuildingSchemaIT.refused;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;

/** T011: the database rules of rooms and associations (ERD v1 §7; changeset housing-003-room). */
class RoomSchemaIT extends PostgresIT {

  private static final LocalDate DAY = LocalDate.of(2026, 11, 21);

  @Autowired JdbcTemplate jdbc;

  @Test
  @Tag("AC-S1-F04-006-06")
  @Tag("BR-RM-02")
  void theFloorMustBeACanonicalPositiveInteger() {
    HousingFixtures fixtures = new HousingFixtures(jdbc);
    UUID building = fixtures.building(10);
    HousingFixtures.Type type = fixtures.roomType(4, DAY);

    for (String floor : List.of("0", "01", "Hầm", "")) {
      refused(() -> fixtures.room(building, floor, type, DAY), "ck_room_floor");
    }
    fixtures.room(building, "10", type, DAY);
  }

  @Test
  @Tag("AC-S1-F04-006-02")
  @Tag("BR-RM-03")
  void aRoomNumberIsUniqueInItsBuildingOnly() {
    HousingFixtures fixtures = new HousingFixtures(jdbc);
    UUID b1 = fixtures.building(5);
    UUID b2 = fixtures.building(5);
    HousingFixtures.Type type = fixtures.roomType(4, DAY);
    fixtures.room(b1, "1", "A101", type, "AVAILABLE", DAY);

    refused(
        () -> fixtures.room(b1, "1", "A101", type, "AVAILABLE", DAY), "uq_room_building_number");
    fixtures.room(b2, "1", "A101", type, "AVAILABLE", DAY);
  }

  @Test
  @Tag("AC-S1-F04-006-03")
  @Tag("BR-RM-03")
  void aRoomNumberIsUniqueIgnoringCase() {
    HousingFixtures fixtures = new HousingFixtures(jdbc);
    UUID building = fixtures.building(5);
    HousingFixtures.Type type = fixtures.roomType(4, DAY);
    fixtures.room(building, "1", "A101", type, "AVAILABLE", DAY);

    refused(
        () -> fixtures.room(building, "1", "a101", type, "AVAILABLE", DAY),
        "uq_room_building_number");
  }

  @Test
  @Tag("AC-S1-F04-006-06")
  @Tag("BR-RM-02")
  void anAssociationCannotUseACapacityVersionOfAnotherType() {
    HousingFixtures fixtures = new HousingFixtures(jdbc);
    UUID building = fixtures.building(5);
    HousingFixtures.Type t1 = fixtures.roomType(4, DAY);
    HousingFixtures.Type t2 = fixtures.roomType(6, DAY);
    UUID room = fixtures.room(building, "1", t1, DAY);

    refused(
        () ->
            fixtures.association(
                room, new HousingFixtures.Type(t1.id(), t2.capacityVersionId()), DAY.plusDays(1)),
        "fk_association_capacity_version");
    refused(() -> fixtures.association(room, t2, DAY), "uq_association_effective_from");
  }

  @Test
  @Tag("AC-S1-F04-006-08")
  @Tag("BR-RM-39")
  @Tag("BR-RT-09")
  @Tag("BR-RT-11")
  void theRoomTableHasNoCapacityBedOrRentColumn() {
    List<String> columns =
        jdbc.queryForList(
            "SELECT column_name FROM information_schema.columns WHERE table_name = 'room'",
            String.class);
    assertThat(columns).contains("id", "building_id", "floor", "room_number", "status");
    assertThat(columns)
        .noneMatch(c -> c.contains("capacity") || c.contains("bed") || c.contains("rent"));
  }
}
