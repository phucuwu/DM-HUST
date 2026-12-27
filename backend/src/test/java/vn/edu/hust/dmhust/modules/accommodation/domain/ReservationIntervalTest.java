package vn.edu.hust.dmhust.modules.accommodation.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** S2-F14 T058: whole business days as a half-open instant interval (data-model §1). */
class ReservationIntervalTest {

  private static final ZoneId HANOI = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final LocalDate JAN_10 = LocalDate.of(2027, 1, 10);
  private static final LocalDate JUN_30 = LocalDate.of(2027, 6, 30);

  private static ReservationInterval stay(LocalDate start, LocalDate end) {
    return ReservationInterval.ofStay(start, end, HANOI);
  }

  @Test
  @Tag("AC-S2-F14-001-07")
  @Tag("BR-RM-40")
  void aStayRunsFromMidnightToMidnightAfterItsLastDay() {
    ReservationInterval interval = stay(JAN_10, JUN_30);

    assertThat(interval.from()).isEqualTo(Instant.parse("2027-01-09T17:00:00Z"));
    assertThat(interval.until()).isEqualTo(Instant.parse("2027-06-30T17:00:00Z"));
    assertThat(interval.contains(interval.from())).isTrue();
    assertThat(interval.contains(interval.until().minusNanos(1000))).isTrue();
    assertThat(interval.contains(interval.until())).isFalse();
  }

  @Test
  @Tag("AC-S2-F14-001-07")
  @Tag("AC-S2-F14-001-11")
  void touchingIntervalsDoNotOverlapAndASharedDayDoes() {
    ReservationInterval first = stay(JAN_10, JUN_30);

    assertThat(first.overlaps(stay(JUN_30.plusDays(1), null))).isFalse();
    assertThat(stay(JUN_30.plusDays(1), null).overlaps(first)).isFalse();
    assertThat(first.overlaps(stay(JUN_30, JUN_30))).isTrue();
    assertThat(stay(JUN_30, JUN_30).overlaps(first)).isTrue();
  }

  @Test
  @Tag("AC-S2-F14-001-07")
  void anOpenEndOverlapsEveryLaterStayAndAnEmptyIntervalNone() {
    ReservationInterval open = stay(JAN_10, null);
    ReservationInterval empty = new ReservationInterval(open.from(), open.from());

    assertThat(open.overlaps(stay(LocalDate.of(2040, 1, 1), LocalDate.of(2040, 1, 1)))).isTrue();
    assertThat(open.overlaps(stay(JAN_10.minusDays(9), JAN_10.minusDays(1)))).isFalse();
    assertThat(empty.overlaps(stay(JAN_10.minusDays(1), JUN_30))).isFalse();
    assertThat(stay(JAN_10.minusDays(1), JUN_30).overlaps(empty)).isFalse();
    assertThatThrownBy(() -> new ReservationInterval(open.from(), open.from().minusSeconds(1)))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
