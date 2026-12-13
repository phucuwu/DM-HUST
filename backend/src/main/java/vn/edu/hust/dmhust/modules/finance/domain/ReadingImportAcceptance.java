package vn.edu.hust.dmhust.modules.finance.domain;

import java.util.*;

/** Acceptance-time facts; the original staged report remains immutable. */
// TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-03 AC-S2-F15-002-07
public record ReadingImportAcceptance(UUID importId, List<Row> rows) {
  public record Row(int index, UUID canonicalReadingId, ReadingImport.Status status) {
    public Row {
      Objects.requireNonNull(canonicalReadingId);
      if (index < 0 || index >= 50000 || status == null || status == ReadingImport.Status.EXCEPTION)
        throw new IllegalArgumentException("Invalid accepted source row");
    }
  }

  public ReadingImportAcceptance {
    Objects.requireNonNull(importId);
    rows = List.copyOf(rows);
    if (rows.isEmpty() || rows.size() > 50000)
      throw new IllegalArgumentException("Invalid accepted row count");
    for (int i = 0; i < rows.size(); i++)
      if (rows.get(i).index() != i)
        throw new IllegalArgumentException("Incomplete accepted source mapping");
  }
}
