package vn.edu.hust.dmhust.modules.student.domain.repository.write;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.domain.CorrectionRequestStatus;
import vn.edu.hust.dmhust.modules.student.domain.repository.read.RequestRow;

/** Persistence operations used by student write use cases. */
public interface CorrectionRequestWriteRepository {
  public static final String OPEN_INDEX = "ux_profile_correction_request_open";

  void insertOpen(UUID id, UUID accountId, Map<String, String> changes, String reason, Instant now);

  Optional<RequestRow> lock(UUID id);

  void decide(
      UUID id, CorrectionRequestStatus decision, UUID admin, String decisionReason, Instant now);

  Optional<RequestRow> find(UUID id);
}
