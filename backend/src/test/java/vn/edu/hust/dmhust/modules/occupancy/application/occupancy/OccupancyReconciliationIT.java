package vn.edu.hust.dmhust.modules.occupancy.application.occupancy;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.identity.application.authorization.RolePermissions;
import vn.edu.hust.dmhust.modules.identity.contract.*;
import vn.edu.hust.dmhust.modules.occupancy.OccupancyTestDatabase;
import vn.edu.hust.dmhust.modules.occupancy.api.DashboardDenialIT;
import vn.edu.hust.dmhust.modules.occupancy.application.*;
import vn.edu.hust.dmhust.modules.occupancy.infrastructure.persistence.adapter.SyntheticOccupancyReadRepositoryAdapter;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

class OccupancyReconciliationIT {
  private static JdbcTemplate jdbc;
  private static final Instant SWITCH = Instant.parse("2026-11-22T00:00:00Z");

  @BeforeAll
  static void prepareDatabase() {
    OccupancyTestDatabase.loadFixture();
    jdbc = new JdbcTemplate(OccupancyTestDatabase.DATA);
  }

  static ReadOccupancyHandler reader(Instant at, RoleCode role) {
    var clock = Clock.fixed(at, ZoneOffset.UTC);
    IdentityQueries identity =
        () ->
            Optional.of(
                new CurrentAccount(
                    DashboardDenialIT.ACCOUNT,
                    DashboardDenialIT.ACCOUNT,
                    Classification.STAFF,
                    Set.of(role),
                    false));
    return new ReadOccupancyHandler(
        new DashboardAccess(new RolePermissions(identity), identity),
        Optional.of(new SyntheticOccupancyReadRepositoryAdapter(jdbc)),
        clock,
        new BusinessCalendar(clock));
  }

  @Test
  @Tag("AC-S1-F05-001-06")
  @Tag("BR-RM-01")
  @Tag("BR-RM-39")
  @Tag("BR-RM-43")
  @Tag("BR-RM-56")
  @Tag("BR-RT-11")
  @Tag("BR-RT-19")
  void capacitySwitchChangesFreeCapacityWhileTheTwoResidentsContinue() {
    var before =
        reader(SWITCH.minusNanos(1000), RoleCode.HOUSING_MANAGER)
            .read("A", "AVAILABLE")
            .rooms()
            .getFirst();
    var after = reader(SWITCH, RoleCode.HOUSING_MANAGER).read("A", "AVAILABLE").rooms().getFirst();
    assertThat(before.roomStatus()).isEqualTo("AVAILABLE");
    assertThat(before.typeStatus()).isEqualTo("ACTIVE");
    assertThat(before.allocatableNow()).isTrue();
    assertThat(before.totalBeds()).isEqualTo(3);
    assertThat(before.freeCapacity()).isOne();
    assertThat(after.totalBeds()).isEqualTo(4);
    assertThat(after.freeCapacity()).isEqualTo(2);
  }

  @Test
  @Tag("AC-S1-F05-001-01")
  @Tag("AC-S1-F05-001-08")
  @Tag("BR-RM-40")
  @Tag("BR-RM-52")
  @Tag("BR-RM-56")
  void compareTwoReadsWithIndependentFixtureRecords() {
    var startRows = fixtureFingerprint();
    var report = reader(SWITCH, RoleCode.HOUSING_MANAGER).read("A", "AVAILABLE");
    assertThat(report.rooms()).hasSize(1);
    var room = report.rooms().getFirst();
    int allocated =
        jdbc.queryForObject(
            "select count(*) from occupancy_demo.stay where room_id=1 and checked_in is null and starts_at <= ? and cancelled is null",
            Integer.class,
            java.sql.Timestamp.from(SWITCH));
    int checkedIn =
        jdbc.queryForObject(
            "select count(*) from occupancy_demo.stay where room_id=1 and checked_in <= ? and checked_out is null",
            Integer.class,
            java.sql.Timestamp.from(SWITCH));
    assertThat(allocated).isOne();
    assertThat(checkedIn).isOne();
    assertThat(room.reserved()).isEqualTo(allocated + checkedIn);
    assertThat(room.physical()).isEqualTo(checkedIn);
    var building = report.buildings().getFirst();
    assertThat(building.freeCapacity()).isEqualTo(room.totalBeds() - allocated - checkedIn);
    assertThat(reader(SWITCH, RoleCode.HOUSING_MANAGER).read("A", "AVAILABLE")).isEqualTo(report);
    assertThat(fixtureFingerprint()).isEqualTo(startRows);
  }

  @Test
  @Tag("AC-S1-F05-002-05")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void postgresRestrictsAssignedBuildingsBeforeTotals() {
    var staff = reader(SWITCH, RoleCode.ACCOMMODATION_STAFF);
    assertThat(staff.read("B", null).rooms()).isEmpty();
    assertThat(staff.read("B", null).buildings()).isEmpty();
    assertThat(staff.read(null, null).buildings())
        .extracting(OccupancyBuildingResult::building)
        .containsExactly("A");
    assertThat(reader(SWITCH, RoleCode.HOUSING_MANAGER).read(null, null).buildings())
        .extracting(OccupancyBuildingResult::building)
        .containsExactly("A", "B");
  }

  @Test
  @Tag("AC-S1-F05-001-08")
  @Tag("AC-S1-F05-001-09")
  @Tag("BR-RM-40")
  @Tag("BR-RM-56")
  void fullEmptyFutureAndUnknownBuildingTotalsStayDistinct() {
    var dashboard = reader(SWITCH, RoleCode.HOUSING_MANAGER);
    var empty = dashboard.read("A", "UNDER_MAINTENANCE").rooms().getFirst();
    assertThat(empty.roomStatus()).isEqualTo("UNDER_MAINTENANCE");
    assertThat(empty.reserved()).isZero();
    assertThat(empty.freeCapacity()).isEqualTo(2);
    assertThat(empty.allocatableNow()).isFalse();
    var full = dashboard.read("B", "AVAILABLE").rooms().getFirst();
    assertThat(full.reserved()).isEqualTo(2);
    assertThat(full.physical()).isOne();
    assertThat(full.freeCapacity()).isZero();
    var unknown = dashboard.read("B", null).buildings().getFirst();
    assertThat(unknown.totalBeds()).isEqualTo(5L);
    assertThat(unknown.reserved()).isNull();
    assertThat(unknown.freeCapacity()).isNull();
    assertThat(
            reader(Instant.parse("2026-12-01T00:00:00Z"), RoleCode.HOUSING_MANAGER)
                .read("A", "AVAILABLE")
                .rooms()
                .getFirst()
                .reserved())
        .isEqualTo(3);
  }

  private String fixtureFingerprint() {
    StringBuilder rows = new StringBuilder();
    for (String relation :
        java.util.List.of("room", "capacity_version", "association", "stay", "staff_building")) {
      rows.append(
          jdbc.queryForObject(
              "select coalesce(string_agg(to_jsonb(t)::text, ',' order by to_jsonb(t)::text),'') from occupancy_demo."
                  + relation
                  + " t",
              String.class));
    }
    return rows.toString();
  }
}
