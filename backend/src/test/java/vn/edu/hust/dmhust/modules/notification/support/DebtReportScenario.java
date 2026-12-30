package vn.edu.hust.dmhust.modules.notification.support;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/**
 * The BSP review example ([NOT] "Review example") on the balance double, for one student: invoice A
 * of October 2026, 1,000,000 VND plus a 50,000 VND adjustment less a 400,000 VND confirmed receipt,
 * leaves 650,000 VND outstanding; invoice B of September 2026 holds a 20,000 VND credit. A Pending
 * 200,000 VND claim is never posted by 2.06, so it is not in the double at all.
 */
public record DebtReportScenario(UUID student, UUID invoiceA, UUID invoiceB) {

  /** The reference of the example: 1 November 2026, 00:00 UTC. */
  public static final Instant REFERENCE = Instant.parse("2026-11-01T00:00:00Z");

  public static final YearMonth OCTOBER = YearMonth.of(2026, 10);
  public static final YearMonth SEPTEMBER = YearMonth.of(2026, 9);
  public static final LocalDate DUE_A = LocalDate.of(2026, 10, 15);
  public static final LocalDate DUE_B = LocalDate.of(2026, 9, 15);

  public static DebtReportScenario seed(FakePostedBalanceQuery balances, String prefix) {
    return seed(balances, prefix, UUID.randomUUID());
  }

  /** The example for {@code student}, for example a real student account with a label. */
  public static DebtReportScenario seed(
      FakePostedBalanceQuery balances, String prefix, UUID student) {
    UUID a =
        balances.issue(
            prefix + "-A",
            student,
            OCTOBER,
            DUE_A,
            1_000_000,
            Instant.parse("2026-10-01T00:00:00Z"));
    balances.adjust(a, 50_000, Instant.parse("2026-10-05T00:00:00Z"));
    balances.receive(a, 400_000, Instant.parse("2026-10-10T00:00:00Z"));
    UUID b =
        balances.issue(
            prefix + "-B",
            student,
            SEPTEMBER,
            DUE_B,
            100_000,
            Instant.parse("2026-09-01T00:00:00Z"));
    balances.receive(b, 120_000, Instant.parse("2026-09-10T00:00:00Z"));
    return new DebtReportScenario(student, a, b);
  }
}
