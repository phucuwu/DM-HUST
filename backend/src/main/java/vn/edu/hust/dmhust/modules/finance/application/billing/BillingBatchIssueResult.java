package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Outcome of issuing a prepared batch: the batch revision that was issued and the completed output
 * of every selected case, newly issued or found already completed. A request replay returns the
 * same values.
 */
public record BillingBatchIssueResult(
    UUID batchId, String revision, List<UUID> invoiceIds, List<UUID> noChargeResultIds) {
  public BillingBatchIssueResult {
    Objects.requireNonNull(batchId);
    Objects.requireNonNull(revision);
    invoiceIds = List.copyOf(invoiceIds);
    noChargeResultIds = List.copyOf(noChargeResultIds);
  }
}
