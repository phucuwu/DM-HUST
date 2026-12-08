package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.math.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class FinanceF1500401Test {
  private static final UUID STUDENT = new UUID(0, 1), A = new UUID(0, 2), B = new UUID(0, 3);

  private static Instant vn(String s) {
    return LocalDateTime.parse(s).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant();
  }

  private static BillableNightPolicy.Stay stay(
      UUID room, String from, String to, boolean checkedIn) {
    return new BillableNightPolicy.Stay(
        STUDENT, room, vn(from), to == null ? null : vn(to), checkedIn);
  }

  private final BillableNightPolicy policy = new BillableNightPolicy(ZoneId.of("Asia/Ho_Chi_Minh"));

  @Test
  @Tag("AC-S2-F15-004-01")
  void provesAc00401() {
    var nights =
        policy.nights(
            YearMonth.of(2026, 1), List.of(stay(A, "2026-01-02T00:00", "2026-01-03T00:00", true)));
    assertThat(nights)
        .extracting(BillableNightPolicy.Night::day)
        .containsExactly(LocalDate.of(2026, 1, 2));
  }

  @Test
  @Tag("AC-S2-F15-004-01")
  void includesJustBeforeMidnightButNotArrivalAtMidnight() {
    assertThat(
            policy.nights(
                YearMonth.of(2026, 1), List.of(stay(A, "2026-01-31T23:59:59.999999", null, true))))
        .hasSize(1);
    assertThat(
            policy.nights(YearMonth.of(2026, 1), List.of(stay(A, "2026-02-01T00:00", null, true))))
        .isEmpty();
  }

  @Test
  @Tag("AC-S2-F15-004-01")
  void refusesConflictingFactsInsteadOfDoubleBilling() {
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            policy.nights(
                YearMonth.of(2026, 1),
                List.of(
                    stay(A, "2026-01-01T00:00", null, true),
                    stay(B, "2026-01-01T12:00", null, true))));
  }
}
