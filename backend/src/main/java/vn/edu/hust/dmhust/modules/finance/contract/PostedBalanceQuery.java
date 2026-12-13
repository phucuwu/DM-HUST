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

  BalancePage dueOn(
      LocalDate date, BalanceReference reference, Optional<InvoiceKey> after, int limit);

  BalancePage firstOverdueOn(
      LocalDate date, BalanceReference reference, Optional<InvoiceKey> after, int limit);
}
