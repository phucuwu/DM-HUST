package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.util.*;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

/** Internal month-result and invoice-adjustment history reader after caller authorization. */
public final class ReadBillingHandler {
  private final FinanceActorGuard actors;
  private final MonthResultReadRepository results;
  private final AdjustmentReadRepository adjustments;

  public ReadBillingHandler(
      FinanceActorGuard actors,
      MonthResultReadRepository results,
      AdjustmentReadRepository adjustments) {
    this.actors = Objects.requireNonNull(actors);
    this.results = Objects.requireNonNull(results);
    this.adjustments = Objects.requireNonNull(adjustments);
  }

  // TRACE: US-S2-F15-006 AC-S2-F15-006-04
  public Optional<MonthResultReadRepository.Current> findMonthResult(UUID resultId) {
    actors.requireRead(Operation.FINANCE_BILLING_READ);
    return results.find(Objects.requireNonNull(resultId));
  }

  // TRACE: US-S2-F15-006 AC-S2-F15-006-04
  public Optional<MonthResultReadRepository.Page> readMonthResultHistory(
      UUID resultId, int page, int size) {
    actors.requireRead(Operation.FINANCE_BILLING_READ);
    validatePage(page, size);
    return results.history(Objects.requireNonNull(resultId), page, size);
  }

  // TRACE: US-S2-F15-007 AC-S2-F15-007-01 AC-S2-F15-007-02
  public Optional<AdjustmentReadRepository.Page> readInvoiceAdjustments(
      UUID invoiceId, int page, int size) {
    actors.requireRead(Operation.FINANCE_INVOICE_READ);
    validatePage(page, size);
    return adjustments.history(Objects.requireNonNull(invoiceId), page, size);
  }

  private static void validatePage(int page, int size) {
    if (page < 0 || size < 1 || size > 100)
      throw new IllegalArgumentException("Invalid history page");
  }
}
