package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingImport;

public interface ImportWriteRepository {
  void insert(ReadingImport source);

  /**
   * Called after complete semantic revalidation and canonical reading writes in the same
   * transaction.
   */
  long markAccepted(UUID id, long expectedRevision, UUID acceptor, Instant acceptedAt);
}
