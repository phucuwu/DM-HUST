package vn.edu.hust.dmhust.modules.finance.contract;

/**
 * Finance receipt posting v1 (S2-F15 {@code receipt-posting-handoff-v1.md}, agreed in record 29 P-1
 * to P-7). C supplies the implementation; C-F16 (payments) calls it from its own application code
 * after it has claimed its own request, locked its actor and the students' FK parents, and
 * validated the canonical receipt. Never called from HTTP.
 *
 * <p>MANDATORY read-write caller transaction; no {@code REQUIRES_NEW}. Inside {@link #apply} C
 * claims the replay row ({@code finance_request}, namespace {@code RECEIPT_POSTING_V1}), takes
 * {@link FinanceBillingGuard} for every invoice owner involved, locks the invoice rows, then calls
 * {@link ReceiptLock#lockAndRecheck} exactly once (P-2 = A), validates the action against the
 * locked ledger and publishes the postings and outcomes with the publication fence last. A thrown
 * exception leaves the caller's transaction to roll back; nothing is committed separately.
 *
 * <p>A replay of the same {@code actionId} and payload returns the original {@link PostingResult}
 * without calling {@code lockReceipt}. A changed payload for a posted {@code actionId}, an
 * over-reversal, an unknown or unissued invoice, a correction of another receipt's action, a wrong
 * source invoice or a fully superseded action is refused with a {@code CONFLICT} {@code
 * DomainException} before any effect.
 */
public interface ReceiptPosting {
  PostingResult apply(ReceiptPostingCommand command, ReceiptLock lockReceipt);
}
