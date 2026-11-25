package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * T018: the effective-dated reads of research R9 against rows dated before, on and after a fixed
 * "today". Future-dated associations are fixtures, Sprint 1 guard only (S4-3).
 */
class HousingQueriesIT extends PostgresIT {

  private static final LocalDate TODAY = LocalDate.of(2026, 11, 21);

  @Autowired HousingReadQueries queries;
  @Autowired RoomTypeRepository types;
  @Autowired JdbcTemplate jdbc;

  private HousingFixtures fixtures;

  @BeforeEach
  void fixtures() {
    fixtures = new HousingFixtures(jdbc);
  }

  @Test
  @Tag("AC-S1-F04-004-02")
  void aTypeIsReferencedByACurrentOrAPendingAssociationOnly_fixture() {
    HousingFixtures.Type used = fixtures.roomType(2, TODAY.minusMonths(1));
    HousingFixtures.Type pending = fixtures.roomType(2, TODAY.minusMonths(1));
    HousingFixtures.Type former = fixtures.roomType(2, TODAY.minusMonths(1));
    HousingFixtures.Type unused = fixtures.roomType(2, TODAY.minusMonths(1));
    UUID building = fixtures.building(5);

    fixtures.room(building, "1", used, TODAY);
    UUID moved = fixtures.room(building, "1", former, TODAY.minusMonths(1));
    fixtures.association(moved, used, TODAY.minusDays(1));
    UUID later = fixtures.room(building, "1", unused, TODAY.minusMonths(1));
    fixtures.association(later, pending, TODAY.plusDays(1));

    assertThat(queries.typeReferenced(used.id(), TODAY)).isTrue();
    assertThat(queries.typeReferenced(pending.id(), TODAY)).as("pending").isTrue();
    assertThat(queries.typeReferenced(former.id(), TODAY)).as("superseded before today").isFalse();
    assertThat(queries.typeReferenced(unused.id(), TODAY)).as("current of 'later'").isTrue();
    assertThat(queries.typeReferenced(fixtures.roomType(2, TODAY).id(), TODAY)).isFalse();
  }

  @Test
  @Tag("AC-S1-F04-005-02")
  void pendingIncomingMeansAnAssociationEffectiveAfterToday_fixture() {
    HousingFixtures.Type target = fixtures.roomType(2, TODAY);
    HousingFixtures.Type other = fixtures.roomType(2, TODAY);
    UUID room = fixtures.room(fixtures.building(5), "1", other, TODAY);

    assertThat(queries.pendingIncoming(target.id(), TODAY)).isFalse();
    fixtures.association(room, target, TODAY.plusMonths(1));
    assertThat(queries.pendingIncoming(target.id(), TODAY)).isTrue();
    assertThat(queries.pendingIncoming(target.id(), TODAY.plusMonths(1)))
        .as("effective then")
        .isFalse();
    assertThat(queries.pendingIncoming(other.id(), TODAY)).isFalse();
  }

  @Test
  @Tag("AC-S1-F04-004-02")
  void derivedValuesFollowTheEffectiveDates_fixture() {
    HousingFixtures.Type first =
        fixtures.roomType("Q" + UUID.randomUUID(), 2, 700_000, "ACTIVE", TODAY.minusMonths(2));
    jdbc.update(
        "INSERT INTO room_type_rent_price (id, room_type_id, monthly_rent, effective_from,"
            + " created_at) VALUES (?, ?, 800000, ?, now()), (?, ?, 900000, ?, now())",
        UUID.randomUUID(),
        first.id(),
        TODAY,
        UUID.randomUUID(),
        first.id(),
        TODAY.plusMonths(1));
    UUID v2 = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO room_type_capacity_version (id, room_type_id, version_number, bed_capacity,"
            + " created_at) VALUES (?, ?, 2, 4, now())",
        v2,
        first.id());
    UUID building = fixtures.building(12);
    UUID room = fixtures.room(building, "10", first, TODAY.minusMonths(1));
    fixtures.room(building, "9", first, TODAY);

    vn.edu.hust.dmhust.modules.housing.application.port.read.HousingReadRepository.RoomTypeAt at =
        queries.roomTypeAt(room, TODAY).orElseThrow();
    assertThat(at.bedCapacity()).as("the association's version, not the latest").isEqualTo(2);
    assertThat(at.monthlyRent()).as("rent effective today").isEqualTo(800_000);
    assertThat(queries.roomTypeAt(room, TODAY.minusMonths(1)).orElseThrow().monthlyRent())
        .isEqualTo(700_000);
    assertThat(queries.typeFigures(first.id(), TODAY).orElseThrow().capacityVersion()).isEqualTo(2);
    assertThat(types.latestCapacityVersion(first.id()).orElseThrow().getId()).isEqualTo(v2);
    assertThat(queries.highestUsedFloor(building)).as("integers: 10 > 9").isEqualTo(10);
    assertThat(queries.highestUsedFloor(fixtures.building(3))).isZero();
  }
}
