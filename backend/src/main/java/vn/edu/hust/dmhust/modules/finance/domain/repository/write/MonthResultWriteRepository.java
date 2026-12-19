package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import java.time.*;
import java.util.*;

/** Month-result preview and reopen persistence under caller-held student billing guards. */
public interface MonthResultWriteRepository {
  record Preview(
      UUID studentAccountId,
      LocalDate billingMonth,
      String basisJson,
      String sourceCoverageJson,
      UUID sourceCorrectionId) {
    public Preview {
      Objects.requireNonNull(studentAccountId);
      Objects.requireNonNull(billingMonth);
      if (billingMonth.getDayOfMonth() != 1
          || Objects.requireNonNull(basisJson).isBlank()
          || Objects.requireNonNull(sourceCoverageJson).isBlank())
        throw new IllegalArgumentException("Invalid prepared preview");
    }
  }

  record SavedPreview(
      UUID resultId,
      UUID studentAccountId,
      LocalDate billingMonth,
      long revision,
      String state,
      UUID currentRevisionId,
      boolean preservedCompleted) {
    public SavedPreview {
      Objects.requireNonNull(resultId);
      Objects.requireNonNull(studentAccountId);
      Objects.requireNonNull(billingMonth);
      Objects.requireNonNull(state);
      Objects.requireNonNull(currentRevisionId);
      if (billingMonth.getDayOfMonth() != 1 || revision < 1)
        throw new IllegalArgumentException("Invalid saved month-result preview");
    }
  }

  record ReopenedResult(
      UUID resultId,
      UUID studentAccountId,
      LocalDate billingMonth,
      long revision,
      UUID currentRevisionId,
      long ledgerRevision,
      Instant postedAt) {
    public ReopenedResult {
      Objects.requireNonNull(resultId);
      Objects.requireNonNull(studentAccountId);
      Objects.requireNonNull(billingMonth);
      Objects.requireNonNull(currentRevisionId);
      Objects.requireNonNull(postedAt);
      if (billingMonth.getDayOfMonth() != 1 || revision < 2 || ledgerRevision < 1)
        throw new IllegalArgumentException("Invalid reopened month result");
    }
  }

  SavedPreview savePreview(
      UUID studentAccountId,
      LocalDate billingMonth,
      String basisJson,
      String sourceCoverageJson,
      UUID sourceCorrectionId,
      UUID actor,
      Instant recordedAt);

  /** Mutate all selected rows before taking the single final publication fence. */
  List<SavedPreview> savePreviews(List<Preview> previews, UUID actor, Instant recordedAt);

  ReopenedResult reopen(
      UUID resultId,
      long expectedRevision,
      UUID sourceCorrectionId,
      String basisJson,
      String sourceCoverageJson,
      UUID actor,
      Instant recordedAt);
}
