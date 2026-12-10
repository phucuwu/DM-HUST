package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.util.List;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingBatchPolicy;

/**
 * Read-only Finance facts after the caller locks every existing source meter in its command
 * transaction.
 */
public interface ReadingSnapshotReadRepository {
  ReadingBatchPolicy.Snapshot readFor(List<ReadingBatchPolicy.SourceRow> source);
}
