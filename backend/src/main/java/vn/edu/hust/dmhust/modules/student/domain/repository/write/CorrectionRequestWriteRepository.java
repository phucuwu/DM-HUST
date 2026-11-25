package vn.edu.hust.dmhust.modules.student.domain.repository.write;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.domain.CorrectionRequestStatus;
import vn.edu.hust.dmhust.modules.student.domain.LockedCorrectionRequest;

/** Persistence operations used by student write use cases. */
public interface CorrectionRequestWriteRepository {

  /**
   * Inserts an OPEN correction request.
   *
   * @throws vn.edu.hust.dmhust.platform.error.DomainException if the student already has an OPEN
   *     correction request
   */
  void insertOpen(UUID id, UUID accountId, Map<String, String> changes, String reason, Instant now);

  Optional<LockedCorrectionRequest> lock(UUID id);

  void decide(
      UUID id, CorrectionRequestStatus decision, UUID admin, String decisionReason, Instant now);
}
