package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;

/** T009: the database rules of {@code building} (ERD v1 §7; changeset housing-001-building). */
class BuildingSchemaIT extends PostgresIT {

  @Autowired JdbcTemplate jdbc;

  static void refused(Runnable write, String constraint) {
    assertThatThrownBy(write::run)
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining(constraint);
  }

  @Test
  @Tag("AC-S1-F04-001-01")
  void codesDifferingOnlyInCaseAreRefusedWhileBothAreNotDeleted() {
    HousingFixtures fixtures = new HousingFixtures(jdbc);
    String code = HousingFixtures.unique("Bc");
    fixtures.building(code, 5, "ACTIVE");

    refused(() -> fixtures.building(code.toLowerCase(), 5, "ACTIVE"), "uq_building_code_active");
    refused(() -> fixtures.building(code.toUpperCase(), 5, "INACTIVE"), "uq_building_code_active");
  }

  @Test
  @Tag("AC-S1-F04-001-04")
  void aCodeIsFreeAgainOnceItsBuildingIsSoftDeleted() {
    HousingFixtures fixtures = new HousingFixtures(jdbc);
    String code = HousingFixtures.unique("Bd");
    UUID first = fixtures.building(code, 5, "ACTIVE");
    jdbc.update("UPDATE building SET is_deleted = true, deleted_at = now() WHERE id = ?", first);

    fixtures.building(code.toLowerCase(), 5, "ACTIVE");
  }

  @Test
  @Tag("AC-S1-F04-001-01")
  void aFloorCountOfZeroIsRefused() {
    HousingFixtures fixtures = new HousingFixtures(jdbc);
    refused(
        () -> fixtures.building(HousingFixtures.unique("Bf"), 0, "ACTIVE"),
        "ck_building_floor_count");
    refused(
        () -> fixtures.building(HousingFixtures.unique("Bs"), 3, "CLOSED"), "ck_building_status");
  }

  @Test
  @Tag("AC-S1-F04-001-04")
  void aDeletedRowNeedsItsDeletionTime() {
    HousingFixtures fixtures = new HousingFixtures(jdbc);
    UUID id = fixtures.building(5);
    refused(
        () -> jdbc.update("UPDATE building SET is_deleted = true WHERE id = ?", id),
        "ck_building_deleted_at");
  }
}
