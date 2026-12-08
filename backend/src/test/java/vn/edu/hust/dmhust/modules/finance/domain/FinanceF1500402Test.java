package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.math.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class FinanceF1500402Test {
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
  @Tag("AC-S2-F15-004-02")
  void provesAc00402() {
    var source =
        new ArrayList<>(
            List.of(
                stay(B, "2026-01-03T00:00", "2026-01-04T00:00", true),
                stay(A, "2026-01-02T00:00", "2026-01-03T00:00", true)));
    var nights = policy.nights(YearMonth.of(2026, 1), source);
    source.clear();
    assertThat(nights).extracting(BillableNightPolicy.Night::roomId).containsExactly(A, B);
    assertThat(nights)
        .extracting(BillableNightPolicy.Night::day)
        .containsExactly(LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 3));
    assertThatThrownBy(() -> nights.clear()).isInstanceOf(UnsupportedOperationException.class);
  }
}
