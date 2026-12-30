package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * One snapshot of a student's Finance readiness sources: the committed head, the student's latest
 * finance revision at and after the reference, whether a change of the student inside the reference
 * revision was posted after the reference timestamp, and the committed month results of the
 * required months. A required month without a result has no row.
 */
public record FinancialReadinessSourceRow(
    long committedRevision,
    long studentRevisionAtReference,
    long studentLatestRevision,
    boolean studentChangedAfterReferenceTime,
    List<MonthRow> months) {

  /** {@code state} is the stored month-result state. */
  public record MonthRow(
      LocalDate billingMonth, String state, boolean hasOriginalInvoice, boolean currentRevision) {
    public MonthRow {
      Objects.requireNonNull(billingMonth);
      Objects.requireNonNull(state);
    }
  }

  public FinancialReadinessSourceRow {
    months = List.copyOf(months);
    if (committedRevision < 0
        || studentRevisionAtReference < 0
        || studentLatestRevision < studentRevisionAtReference
        || studentLatestRevision > committedRevision)
      throw new IllegalStateException("Inconsistent finance revisions");
  }
}
