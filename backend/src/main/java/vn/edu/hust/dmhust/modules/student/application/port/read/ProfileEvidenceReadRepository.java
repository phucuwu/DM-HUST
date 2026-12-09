package vn.edu.hust.dmhust.modules.student.application.port.read;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Reads of supporting-file versions; lists never load the bytes (S2-F12 slice S9). */
public interface ProfileEvidenceReadRepository {

  /** Current versions, ordered by slot. */
  List<EvidenceRow> current(UUID accountId);

  /** Every version, ordered by slot then version. */
  List<EvidenceRow> history(UUID accountId);

  /** The versions current at {@code at}, ordered by slot (contract C-02). */
  List<EvidenceRow> asOf(UUID accountId, Instant at);

  /** One version's bytes, only when it belongs to {@code accountId}. */
  Optional<EvidenceContentRow> content(UUID accountId, UUID fileId);
}
