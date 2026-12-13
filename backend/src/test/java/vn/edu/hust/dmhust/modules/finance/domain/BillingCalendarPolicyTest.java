package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.math.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class BillingCalendarPolicyTest {

  private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

  private static BillingCalendarPolicy at(String local) {
    return new BillingCalendarPolicy(
        Clock.fixed(LocalDateTime.parse(local).atZone(VN).toInstant(), ZoneOffset.UTC), VN);
  }

  @Test
  @Tag("AC-S2-F15-006-01")
  void issueOnlyAfterMonthEndAndDueNotBeforeIssuance() {
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            at("2026-01-31T23:59:59.999999")
                .validateIssue(YearMonth.of(2026, 1), LocalDate.of(2026, 2, 1)));
    at("2026-02-01T00:00").validateIssue(YearMonth.of(2026, 1), LocalDate.of(2026, 2, 1));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            at("2026-02-01T00:00").validateIssue(YearMonth.of(2026, 1), LocalDate.of(2026, 1, 31)));
  }

  @Test
  @Tag("AC-S2-F15-006-01")
  void paymentIsOnTimeUntilVietnamDayEnds() {
    assertThat(at("2026-02-01T23:59:59.999999").isOverdue(LocalDate.of(2026, 2, 1))).isFalse();
    assertThat(at("2026-02-02T00:00").isOverdue(LocalDate.of(2026, 2, 1))).isTrue();
  }
}
