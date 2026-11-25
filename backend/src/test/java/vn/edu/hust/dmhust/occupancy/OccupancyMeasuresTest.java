package vn.edu.hust.dmhust.occupancy;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.occupancy.domain.Occupancy;
import vn.edu.hust.dmhust.modules.occupancy.domain.Occupancy.Counts;
import vn.edu.hust.dmhust.modules.occupancy.domain.Occupancy.Stay;

class OccupancyMeasuresTest {
  private final Instant now = Instant.parse("2026-11-22T05:00:00Z");
  private final ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");
  private final Stay present = new Stay(now.minusSeconds(60), null, now, null, null);
  private final Stay allocated = new Stay(now, null, null, null, null);

  @Test
  @Tag("AC-S1-F05-001-02")
  @Tag("BR-RM-40")
  void futureArrivalStartsReservingAtItsStart() {
    Instant tomorrow = now.plusSeconds(86400);
    var stays = List.of(present, new Stay(tomorrow, null, null, null, null));
    assertThat(Occupancy.count(now, zone, 4, "AVAILABLE", "ACTIVE", true, true, stays))
        .isEqualTo(new Counts(4, 1, 1, 3, true));
    assertThat(Occupancy.count(tomorrow, zone, 4, "AVAILABLE", "ACTIVE", true, true, stays))
        .isEqualTo(new Counts(4, 2, 1, 2, true));
  }

  @Test
  @Tag("AC-S1-F05-001-04")
  @Tag("BR-RM-01")
  @Tag("BR-RM-40")
  @Tag("BR-RM-52")
  @Tag("BR-RM-56")
  void emptyFullAndOverReservedRoomsRetainTheirDescriptiveCounts() {
    assertThat(count("AVAILABLE", "ACTIVE", List.of())).isEqualTo(new Counts(2, 0, 0, 2, true));
    assertThat(count("AVAILABLE", "ACTIVE", List.of(allocated, present)))
        .isEqualTo(new Counts(2, 2, 1, 0, false));
    assertThat(count("AVAILABLE", "ACTIVE", List.of(allocated, present, allocated)))
        .isEqualTo(new Counts(2, 3, 1, 0, false));
  }

  @Test
  @Tag("AC-S1-F05-001-07")
  @Tag("BR-RM-05")
  @Tag("BR-RM-09")
  @Tag("BR-RM-15")
  @Tag("BR-RM-40")
  @Tag("BR-RM-52")
  @Tag("BR-RM-53")
  @Tag("BR-RT-22")
  void inactiveAndMaintenancePreserveCountsAndPreventAllocation() {
    for (String status : List.of("UNDER_MAINTENANCE", "INACTIVE")) {
      assertThat(count(status, "ACTIVE", List.of(present)))
          .isEqualTo(new Counts(2, 1, 1, 1, false));
    }
    assertThat(count("AVAILABLE", "INACTIVE", List.of(allocated)))
        .isEqualTo(new Counts(2, 1, 0, 1, false));
  }

  @Test
  @Tag("AC-S1-F05-001-07")
  @Tag("BR-RM-52")
  @Tag("BR-RT-22")
  void nonCanonicalStatusCasingIsNotTreatedAsAllocatable() {
    assertThat(count("Available", "ACTIVE", List.of()).allocatableNow()).isFalse();
    assertThat(count("AVAILABLE", "Active", List.of()).allocatableNow()).isFalse();
  }

  private Counts count(String room, String type, List<Stay> stays) {
    return Occupancy.count(now, zone, 2, room, type, true, true, stays);
  }
}
