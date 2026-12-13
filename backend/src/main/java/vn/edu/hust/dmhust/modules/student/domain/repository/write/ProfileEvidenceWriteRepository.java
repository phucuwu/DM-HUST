package vn.edu.hust.dmhust.modules.student.domain.repository.write;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Supporting-file versions of a student profile (S2-F12 slice S9). A version is stored once and
 * only its ending is recorded later; no version is ever deleted.
 */
public interface ProfileEvidenceWriteRepository {

  /** Every stored version of the student's files, withdrawn and superseded ones included. */
  record StoredTotals(int versions, long bytes) {}

  /** The totals that count against the per-account quota; call under {@link #lockStudent}. */
  StoredTotals storedTotals(UUID accountId);

  /** The slot's current version, if any. */
  record CurrentVersion(UUID fileId, int version) {}

  /**
   * Locks the student's {@code student} row {@code FOR UPDATE} until the transaction ends, so file
   * changes of one student serialize. False when the account has no profile.
   */
  boolean lockStudent(UUID accountId);

  /** The current version of the slot: neither superseded nor removed. */
  Optional<CurrentVersion> current(UUID accountId, String slot);

  /** The highest version the slot ever had, 0 for none. */
  int lastVersion(UUID accountId, String slot);

  /** Stores one new current version. */
  void store(
      UUID fileId,
      UUID accountId,
      String slot,
      int version,
      String contentType,
      byte[] content,
      String sha256,
      Instant at);

  /** Ends a current version because a newer one replaced it. */
  void supersede(UUID fileId, Instant at);

  /** Ends a current version because the student removed the file; it stays in the history. */
  void retire(UUID fileId, Instant at);
}
