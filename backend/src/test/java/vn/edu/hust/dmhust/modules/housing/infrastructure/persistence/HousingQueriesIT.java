package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomReadRepository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeAtRow;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeReadRepository;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.BuildingWriteRepository;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.RoomTypeWriteRepository;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.jpa.RoomTypeJpaRepository;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * T018: the effective-dated reads of research R9 against rows dated before, on and after a fixed
 * "today". Future-dated associations are fixtures, Sprint 1 guard only (S4-3).
 */
class HousingQueriesIT extends PostgresIT {

  private static final LocalDate TODAY = LocalDate.of(2026, 11, 21);

  @Autowired RoomReadRepository roomReads;
  @Autowired RoomTypeReadRepository roomTypeReads;
  @Autowired BuildingWriteRepository buildings;
  @Autowired RoomTypeWriteRepository roomTypes;
  @Autowired RoomTypeJpaRepository types;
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

    assertThat(roomTypes.isReferenced(used.id(), TODAY)).isTrue();
    assertThat(roomTypes.isReferenced(pending.id(), TODAY)).as("pending").isTrue();
    assertThat(roomTypes.isReferenced(former.id(), TODAY)).as("superseded before today").isFalse();
    assertThat(roomTypes.isReferenced(unused.id(), TODAY)).as("current of 'later'").isTrue();
    assertThat(roomTypes.isReferenced(fixtures.roomType(2, TODAY).id(), TODAY)).isFalse();
  }

  @Test
  @Tag("AC-S1-F04-005-02")
  void pendingIncomingMeansAnAssociationEffectiveAfterToday_fixture() {
    HousingFixtures.Type target = fixtures.roomType(2, TODAY);
    HousingFixtures.Type other = fixtures.roomType(2, TODAY);
    UUID room = fixtures.room(fixtures.building(5), "1", other, TODAY);

    assertThat(roomTypes.hasPendingIncoming(target.id(), TODAY)).isFalse();
    fixtures.association(room, target, TODAY.plusMonths(1));
    assertThat(roomTypes.hasPendingIncoming(target.id(), TODAY)).isTrue();
    assertThat(roomTypes.hasPendingIncoming(target.id(), TODAY.plusMonths(1)))
        .as("effective then")
        .isFalse();
    assertThat(roomTypes.hasPendingIncoming(other.id(), TODAY)).isFalse();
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

    RoomTypeAtRow at = roomReads.roomTypeAt(room, TODAY).orElseThrow();
    assertThat(at.bedCapacity()).as("the association's version, not the latest").isEqualTo(2);
    assertThat(at.monthlyRent()).as("rent effective today").isEqualTo(800_000);
    assertThat(roomReads.roomTypeAt(room, TODAY.minusMonths(1)).orElseThrow().monthlyRent())
        .isEqualTo(700_000);
    assertThat(roomTypeReads.typeFigures(first.id(), TODAY).orElseThrow().capacityVersion())
        .isEqualTo(2);
    assertThat(types.latestCapacityVersion(first.id()).orElseThrow().getId()).isEqualTo(v2);
    assertThat(buildings.highestUsedFloor(building)).as("integers: 10 > 9").isEqualTo(10);
    assertThat(buildings.highestUsedFloor(fixtures.building(3))).isZero();
  }
}
