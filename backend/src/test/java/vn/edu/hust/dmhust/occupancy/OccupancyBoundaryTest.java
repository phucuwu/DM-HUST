package vn.edu.hust.dmhust.occupancy;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.occupancy.domain.Occupancy;
import vn.edu.hust.dmhust.modules.occupancy.domain.Occupancy.Counts;
import vn.edu.hust.dmhust.modules.occupancy.domain.Occupancy.Stay;

class OccupancyBoundaryTest {
  private final ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");
  private final LocalDate lastDay = LocalDate.of(2026, 11, 21);
  private final Instant boundary = lastDay.plusDays(1).atStartOfDay(zone).toInstant();

  private Counts count(Instant at, List<Stay> stays) {
    return Occupancy.count(at, zone, 2, "AVAILABLE", "ACTIVE", true, true, stays);
  }

  @Test
  @Tag("AC-S1-F05-001-05")
  @Tag("BR-RM-01")
  @Tag("BR-RM-40")
  void releasesAtLocalMidnightAndReplacementStartsAtThatInstant() {
    var old = new Stay(boundary.minusSeconds(86400), lastDay, null, null, null);
    var next = new Stay(boundary, null, null, null, null);
    assertThat(count(boundary.minusNanos(1), List.of(old, next)).reserved()).isOne();
    assertThat(count(boundary, List.of(old)).reserved()).isZero();
    assertThat(count(boundary, List.of(next)).reserved()).isOne();
  }

  @Test
  @Tag("AC-S1-F05-001-05")
  @Tag("BR-RM-40")
  void recordedDepartureUsesItsEffectiveInstantAndOverstayContinuesUntilThen() {
    Instant start = boundary.minusSeconds(86400);
    var beforeEntry = new Stay(start, lastDay, start, null, null);
    var afterEntry = new Stay(start, lastDay, start, boundary.plusSeconds(9 * 3600), null);
    Instant ten = boundary.plusSeconds(10 * 3600);
    assertThat(count(ten, List.of(beforeEntry))).isEqualTo(new Counts(2, 1, 1, 1, true));
    assertThat(count(ten, List.of(afterEntry))).isEqualTo(new Counts(2, 0, 0, 2, true));
    assertThat(count(afterEntry.checkedOut().minusNanos(1), List.of(afterEntry)).physical())
        .isOne();
    assertThat(count(afterEntry.checkedOut(), List.of(afterEntry)).physical()).isZero();
    var cancelled = new Stay(start, null, null, null, boundary);
    assertThat(count(boundary.minusNanos(1), List.of(cancelled)).reserved()).isOne();
    assertThat(count(boundary, List.of(cancelled))).isEqualTo(new Counts(2, 0, 0, 2, true));
  }

  @Test
  @Tag("AC-S1-F05-001-09")
  @Tag("BR-RM-40")
  @Tag("BR-RM-56")
  void unknownFactsPropagateOnlyToDependentMeasures() {
    assertThat(Occupancy.count(boundary, zone, 2, "AVAILABLE", "ACTIVE", false, true, List.of()))
        .isEqualTo(new Counts(2, null, 0, null, null));
    assertThat(Occupancy.count(boundary, zone, 2, "AVAILABLE", "ACTIVE", true, false, List.of()))
        .isEqualTo(new Counts(2, 0, null, 2, true));
    assertThat(Occupancy.count(boundary, zone, null, "AVAILABLE", "ACTIVE", true, true, List.of()))
        .isEqualTo(new Counts(null, 0, 0, null, null));
    assertThat(
            Occupancy.count(
                    boundary, zone, null, "UNDER_MAINTENANCE", "ACTIVE", false, false, List.of())
                .allocatableNow())
        .isFalse();
    assertThat(
            Occupancy.count(boundary, zone, 2, "AVAILABLE", null, true, true, List.of())
                .allocatableNow())
        .isNull();
  }
}
