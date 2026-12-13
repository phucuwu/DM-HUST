package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.math.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class FinanceF1500403Test {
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
  @Tag("AC-S2-F15-004-03")
  void provesAc00403() {
    assertThat(
            policy.nights(
                YearMonth.of(2026, 1),
                List.of(stay(A, "2026-01-02T07:00", "2026-01-02T20:00", true))))
        .isEmpty();
    assertThat(
            policy.nights(YearMonth.of(2026, 1), List.of(stay(A, "2026-01-01T00:00", null, false))))
        .isEmpty();
    // Temporary absence does not end a CheckedIn segment that retains the place.
    assertThat(
            policy.nights(YearMonth.of(2026, 1), List.of(stay(A, "2026-01-01T00:00", null, true))))
        .hasSize(31);
  }
}
