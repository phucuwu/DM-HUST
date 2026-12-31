package vn.edu.hust.dmhust.modules.finance.contract;

import java.time.*;
import java.util.Optional;

/**
 * Trusted-purpose v1 offer. Consumers authorize scope and retain the same filter/reference across
 * pages.
 */
public interface PostedBalanceQuery {
  BalanceReference captureReadReference(Instant asOf);

  BalancePage readAt(
      BalanceReference reference, BalanceFilter filter, Optional<InvoiceKey> after, int limit);

  BalancePage readReportAt(
      BalanceReference reference, BalanceFilter filter, Optional<InvoiceKey> after, int limit);

  /**
   * The rows {@link #readReportAt} returns after {@code after}, without computing full-set totals
   * or cursor validation again. Only for a caller whose first {@link #readReportAt} page at the
   * same reference and filter was complete; after an incomplete page, keep to {@link
   * #readReportAt}.
   */
  default BalanceSlice reportRowsAfter(
      BalanceReference reference, BalanceFilter filter, InvoiceKey after, int limit) {
    BalancePage page = readReportAt(reference, filter, Optional.of(after), limit);
    return new BalanceSlice(page.rows(), page.reference(), page.nextKey());
  }

  BalancePage dueOn(
      LocalDate date, BalanceReference reference, Optional<InvoiceKey> after, int limit);

  BalancePage firstOverdueOn(
      LocalDate date, BalanceReference reference, Optional<InvoiceKey> after, int limit);

  /**
   * Same posted basis as {@link #dueOn} without computing full-set totals or cursor validation.
   * Intended for trusted sequential keyset callers such as reminder jobs.
   */
  default BalanceSlice dueRowsOn(
      LocalDate date, BalanceReference reference, Optional<InvoiceKey> after, int limit) {
    BalancePage page = dueOn(date, reference, after, Math.min(limit, 100));
    return new BalanceSlice(page.rows(), page.reference(), page.nextKey());
  }

  /**
   * Same posted basis as {@link #firstOverdueOn} without computing full-set totals or cursor
   * validation.
   */
  default BalanceSlice firstOverdueRowsOn(
      LocalDate date, BalanceReference reference, Optional<InvoiceKey> after, int limit) {
    return dueRowsOn(date.minusDays(1), reference, after, limit);
  }
}
