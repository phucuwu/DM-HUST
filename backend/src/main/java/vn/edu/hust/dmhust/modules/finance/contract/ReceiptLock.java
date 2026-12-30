package vn.edu.hust.dmhust.modules.finance.contract;

import java.util.UUID;

/**
 * Supplied by C-F16 for one {@link ReceiptPosting#apply} call. Takes only F16's receipt/claim tier
 * (after C's guard and invoice tiers) and re-checks {@code expectedReceiptRevision}; it throws to
 * refuse, which rolls the whole caller transaction back. It must not call back into Finance.
 */
@FunctionalInterface
public interface ReceiptLock {
  void lockAndRecheck(UUID receiptId, String expectedReceiptRevision);
}
