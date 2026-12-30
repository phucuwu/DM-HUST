package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.util.List;

/** One snapshot of generated attribution: the committed Finance head and every matching row. */
public record GeneratedObligationSnapshot(
    long committedRevision, List<GeneratedObligationRow> rows) {
  public GeneratedObligationSnapshot {
    rows = List.copyOf(rows);
    if (committedRevision < 0) throw new IllegalStateException("Negative committed revision");
  }
}
