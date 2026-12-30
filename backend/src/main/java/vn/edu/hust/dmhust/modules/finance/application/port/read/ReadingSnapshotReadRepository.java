package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingBatchPolicy;

/**
 * Read-only Finance facts after the caller locks every existing source meter in its command
 * transaction.
 */
public interface ReadingSnapshotReadRepository {
  enum CorrectionContextProblem {
    CURRENT_REVISION_UNAVAILABLE,
    EVIDENCE_UNAVAILABLE,
    EVIDENCE_INTEGRITY,
    EVIDENCE_PURPOSE_UNSUPPORTED,
    ROLLOVER_PROOF_UNAVAILABLE
  }

  /** Refuses a correction snapshot instead of treating unknown retained proof as no rollover. */
  final class CorrectionContextUnavailableException extends IllegalStateException {
    private final CorrectionContextProblem problem;
    private final UUID evidenceReference;

    public CorrectionContextUnavailableException(
        CorrectionContextProblem problem, UUID evidenceReference) {
      super("Retained correction context is unavailable");
      this.problem = java.util.Objects.requireNonNull(problem);
      this.evidenceReference = evidenceReference;
    }

    public CorrectionContextProblem problem() {
      return problem;
    }

    public java.util.Optional<UUID> evidenceReference() {
      return java.util.Optional.ofNullable(evidenceReference);
    }
  }

  ReadingBatchPolicy.Snapshot readFor(List<ReadingBatchPolicy.SourceRow> source);

  ReadingBatchPolicy.Snapshot readForCorrection(
      List<ReadingBatchPolicy.SourceRow> source, UUID replacedReadingId);

  /**
   * A correction snapshot that also verifies {@code replacementRollover}, a ROLLOVER proof named
   * for the interval the corrected observation closes. It supersedes the target's own retained
   * proof; an unreadable or undecodable replacement refuses with {@code
   * ROLLOVER_PROOF_UNAVAILABLE}.
   */
  ReadingBatchPolicy.Snapshot readForCorrection(
      List<ReadingBatchPolicy.SourceRow> source, UUID replacedReadingId, UUID replacementRollover);
}
