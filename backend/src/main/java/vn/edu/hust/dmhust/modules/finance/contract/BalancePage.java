package vn.edu.hust.dmhust.modules.finance.contract;

import java.util.*;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;

public record BalancePage(
    List<BalanceRow> rows,
    BalanceTotals totals,
    boolean complete,
    Set<SourceProblem> completenessReasons,
    BalanceReference reference,
    Optional<InvoiceKey> nextKey) {
  public BalancePage {
    rows = List.copyOf(rows);
    completenessReasons = Set.copyOf(completenessReasons);
    Objects.requireNonNull(totals);
    Objects.requireNonNull(reference);
    Objects.requireNonNull(nextKey);
    if (complete != completenessReasons.isEmpty() || complete != totals.complete())
      throw new IllegalArgumentException("Inconsistent page coverage");
    InvoiceKey previous = null;
    for (var row : rows) {
      if (!row.reference().equals(reference)
          || (previous != null && previous.compareTo(row.key()) >= 0))
        throw new IllegalArgumentException("Unstable or mixed-reference page");
      previous = row.key();
    }
    if (nextKey.isPresent() && !nextKey.get().equals(previous))
      throw new IllegalArgumentException("Invalid next key");
  }
}
