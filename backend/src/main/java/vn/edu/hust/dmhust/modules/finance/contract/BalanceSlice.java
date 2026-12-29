package vn.edu.hust.dmhust.modules.finance.contract;

import java.util.*;

/** One ordered keyset page of posted invoice rows without full-set totals. */
public record BalanceSlice(
    List<BalanceRow> rows, BalanceReference reference, Optional<InvoiceKey> nextKey) {
  public BalanceSlice {
    rows = List.copyOf(rows);
    Objects.requireNonNull(reference);
    Objects.requireNonNull(nextKey);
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
