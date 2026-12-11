package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy.Assignment;

/** Create one interval in the caller's authorized transaction, after acquiring the parent locks. */
public interface MeterAssignmentWriteRepository {
  void insert(UUID id, Assignment assignment, UUID evidence, UUID actor, Instant recordedAt);

  /** Close an open interval after complete source/protected-basis validation and earlier guards. */
  void close(
      UUID id,
      long expectedRevision,
      Assignment previous,
      Instant boundary,
      UUID evidence,
      String reason,
      UUID actor,
      Instant recordedAt);
}
