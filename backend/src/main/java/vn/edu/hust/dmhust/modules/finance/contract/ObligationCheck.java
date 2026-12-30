package vn.edu.hust.dmhust.modules.finance.contract;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The guard's answer. {@code allowed} is true exactly when {@code conflicts} is empty; there is no
 * partial allowance. {@code conflicts} holds every conflict, sorted by month, student, kind and
 * invoice. {@code financeRevision} is the committed Finance head the snapshot saw.
 */
public record ObligationCheck(
    boolean allowed, List<ObligationConflict> conflicts, long financeRevision) {

  public ObligationCheck {
    conflicts = List.copyOf(conflicts);
    if (financeRevision < 0) throw new IllegalArgumentException("Negative finance revision");
    if (allowed != conflicts.isEmpty())
      throw new IllegalArgumentException("Allowance disagrees with the conflicts");
  }

  /** The distinct issued invoices that block the change, in list order (G-7). */
  public Set<UUID> invoiceIds() {
    var ids = new LinkedHashSet<UUID>();
    conflicts.forEach(c -> c.invoiceId().ifPresent(ids::add));
    return ids;
  }

  /**
   * The latest blocked month; a change effective after it clears every conflict of this snapshot
   * (BR-RT-32, BR-RM-55).
   */
  public Optional<LocalDate> latestConflictMonth() {
    return conflicts.stream().map(ObligationConflict::billingMonth).max(Comparator.naturalOrder());
  }
}
