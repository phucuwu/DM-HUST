package vn.edu.hust.dmhust.modules.application.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * S2-F13 T011, overlap part only. The intake-range part (AC-S2-F13-002-04) waits for the BA's
 * intake documents (spec OPEN-13).
 */
class StayRangeTest {

  private static StayRange range(String start, String end) {
    return new StayRange(LocalDate.parse(start), LocalDate.parse(end));
  }

  @Test
  void aStartAfterTheEndIsRefusedAndASingleDayIsAllowed() {
    assertThatThrownBy(() -> range("2027-07-02", "2027-07-01"))
        .isInstanceOfSatisfying(
            DomainException.class, e -> assertThat(e.code()).isEqualTo("VALIDATION_FAILED"));
    assertThat(range("2027-07-01", "2027-07-01").start()).isEqualTo(LocalDate.of(2027, 7, 1));
  }

  @Test
  void rangesOverlapWhenTheyShareAnyDay() {
    StayRange spring = range("2027-01-01", "2027-06-30");

    assertThat(spring.overlaps(range("2027-06-30", "2027-08-31"))).isTrue();
    assertThat(spring.overlaps(range("2026-12-01", "2027-01-01"))).isTrue();
    assertThat(spring.overlaps(range("2027-02-01", "2027-03-01"))).isTrue();
    assertThat(spring.overlaps(range("2026-01-01", "2027-12-31"))).isTrue();
  }

  @Test
  void adjacentRangesDoNotOverlap() {
    StayRange spring = range("2027-01-01", "2027-06-30");

    assertThat(spring.overlaps(range("2027-07-01", "2027-08-31"))).isFalse();
    assertThat(spring.overlaps(range("2026-09-01", "2026-12-31"))).isFalse();
    assertThat(range("2027-07-01", "2027-08-31").overlaps(spring)).isFalse();
  }

  @Test
  void aStayInsideEqualToOrShorterThanTheIntakeIsWithin() {
    StayRange intake = new StayRange(LocalDate.of(2026, 9, 1), LocalDate.of(2027, 1, 31));
    assertThat(intake.within(intake)).isTrue();
    assertThat(new StayRange(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 12, 31)).within(intake))
        .isTrue();
    assertThat(new StayRange(LocalDate.of(2026, 8, 31), LocalDate.of(2026, 12, 31)).within(intake))
        .isFalse();
    assertThat(new StayRange(LocalDate.of(2026, 9, 1), LocalDate.of(2027, 2, 1)).within(intake))
        .isFalse();
  }
}
