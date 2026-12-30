package vn.edu.hust.dmhust.modules.finance.contract;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The committed effect of one {@link ReceiptPostingCommand}: its single ledger revision and posting
 * time, the first balance reference that includes it, its ledger rows in publication order and
 * every invoice and invoice owner it touched. A replay returns the same value.
 */
public record PostingResult(
    UUID actionId,
    UUID receiptId,
    long ledgerRevision,
    Instant postedAt,
    BalanceReference reference,
    List<UUID> postingIds,
    Set<UUID> affectedInvoiceIds,
    Set<UUID> affectedStudentIds) {
  public PostingResult {
    Objects.requireNonNull(actionId);
    Objects.requireNonNull(receiptId);
    Objects.requireNonNull(postedAt);
    Objects.requireNonNull(reference);
    postingIds = List.copyOf(postingIds);
    affectedInvoiceIds = Set.copyOf(affectedInvoiceIds);
    affectedStudentIds = Set.copyOf(affectedStudentIds);
    if (ledgerRevision < 1
        || reference.ledgerRevision() != ledgerRevision
        || !reference.asOf().equals(postedAt)
        || postingIds.isEmpty()
        || affectedInvoiceIds.isEmpty()
        || affectedStudentIds.isEmpty())
      throw new IllegalArgumentException("Invalid receipt posting result");
  }
}
