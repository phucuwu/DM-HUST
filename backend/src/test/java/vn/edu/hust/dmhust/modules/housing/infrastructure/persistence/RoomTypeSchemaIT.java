package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import static vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.BuildingSchemaIT.refused;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * T010: the database rules of room types, capacity versions and rents (ERD v1 §7; changeset
 * housing-002-room-type).
 */
class RoomTypeSchemaIT extends PostgresIT {

  private static final LocalDate DAY = LocalDate.of(2026, 11, 21);

  @Autowired JdbcTemplate jdbc;

  @Test
  @Tag("AC-S1-F04-002-02")
  @Tag("BR-RT-25")
  void namesAreUniqueIgnoringCaseOverActiveAndInactiveTypes() {
    HousingFixtures fixtures = new HousingFixtures(jdbc);
    String name = HousingFixtures.unique("Std");
    fixtures.roomType(name, 4, 1L, "INACTIVE", DAY);

    refused(() -> fixtures.roomType(name.toLowerCase(), 4, 1L, "ACTIVE", DAY), "uq_room_type_name");
  }

  @Test
  @Tag("AC-S1-F04-002-03")
  @Tag("BR-RT-02")
  @Tag("BR-RT-11")
  @Tag("BR-RT-26")
  void capacityAndRentMustBePositive() {
    HousingFixtures fixtures = new HousingFixtures(jdbc);
    refused(
        () -> fixtures.roomType(HousingFixtures.unique("Z"), 0, 1L, "ACTIVE", DAY),
        "ck_capacity_version_bed_capacity");
    refused(
        () -> fixtures.roomType(HousingFixtures.unique("Z"), 1, 0L, "ACTIVE", DAY),
        "ck_rent_price_monthly_rent");
  }

  @Test
  @Tag("AC-S1-F04-002-03")
  @Tag("BR-RT-02")
  @Tag("BR-RT-11")
  @Tag("BR-RT-26")
  void versionNumbersAndRentDatesAreUniquePerType() {
    HousingFixtures fixtures = new HousingFixtures(jdbc);
    HousingFixtures.Type type = fixtures.roomType(4, DAY);

    refused(
        () ->
            jdbc.update(
                "INSERT INTO room_type_capacity_version (id, room_type_id, version_number,"
                    + " bed_capacity, created_at) VALUES (?, ?, 1, 6, now())",
                UUID.randomUUID(),
                type.id()),
        "uq_capacity_version_number");
    refused(
        () ->
            jdbc.update(
                "INSERT INTO room_type_rent_price (id, room_type_id, monthly_rent, effective_from,"
                    + " created_at) VALUES (?, ?, 2, ?, now())",
                UUID.randomUUID(),
                type.id(),
                DAY),
        "uq_rent_price_effective_from");
  }
}
