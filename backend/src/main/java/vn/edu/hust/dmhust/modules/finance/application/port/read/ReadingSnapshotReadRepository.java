package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingBatchPolicy;

/**
 * Read-only Finance facts after the caller locks every existing source meter in its command
 * transaction.
 */
public interface ReadingSnapshotReadRepository {
  ReadingBatchPolicy.Snapshot readFor(List<ReadingBatchPolicy.SourceRow> source);

  ReadingBatchPolicy.Snapshot readForCorrection(
      List<ReadingBatchPolicy.SourceRow> source, UUID replacedReadingId);
}
