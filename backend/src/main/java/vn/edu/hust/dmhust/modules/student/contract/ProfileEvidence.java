package vn.edu.hust.dmhust.modules.student.contract;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A student's supporting files for application review (S2-F12 contract C-02; AC-S2-F12-010-02,
 * 010-03). Versions are immutable, so a read "as of" an instant returns the same versions whenever
 * it runs, and a decision made on them can be reproduced. The caller (2.04) checks that it reviews
 * an application of this student within its scope before it asks; this contract does not.
 */
public interface ProfileEvidence {

  /** One file version: its reference, slot, type, size, digest and upload instant. */
  record EvidenceFile(
      UUID fileId,
      String slot,
      int version,
      String contentType,
      long sizeBytes,
      String sha256,
      Instant uploadedAt) {}

  /** The bytes of one version, with its content type. */
  record EvidenceContent(UUID fileId, String contentType, byte[] content) {

    public EvidenceContent {
      content = content.clone();
    }

    @Override
    public byte[] content() {
      return content.clone();
    }
  }

  /**
   * The versions current at {@code at}: for each slot, the version uploaded at or before {@code at}
   * and neither superseded nor removed by then. Ordered by slot. Empty for an unknown account.
   *
   * <p>Joins the caller's transaction, which must not be read-only: it first takes the student row
   * {@code FOR SHARE}, the row an upload or withdrawal holds {@code FOR UPDATE}, so it waits for an
   * in-flight change and the same call returns the same versions before and after that change
   * commits. {@code at} is expected not to lie after the call.
   */
  List<EvidenceFile> asOf(UUID accountId, Instant at);

  /** The bytes of one version of this student's files; empty when it is not theirs. */
  Optional<EvidenceContent> content(UUID accountId, UUID fileId);
}
