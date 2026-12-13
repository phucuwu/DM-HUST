package vn.edu.hust.dmhust.modules.student.application.evidence;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.student.application.error.ProfileErrors;
import vn.edu.hust.dmhust.modules.student.application.port.read.EvidenceContentRow;
import vn.edu.hust.dmhust.modules.student.application.port.read.EvidenceRow;
import vn.edu.hust.dmhust.modules.student.application.port.read.ProfileEvidenceReadRepository;
import vn.edu.hust.dmhust.modules.student.contract.ProfileEvidence;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * Reads of supporting files: the owner's own list and bytes (AC-S2-F12-010-01, 010-03), and the "as
 * of" contract C-02 for application review (010-02).
 */
@Service
@Transactional(readOnly = true)
public class ReadProfileEvidenceHandler implements ProfileEvidence {

  private final IdentityQueries identity;
  private final ProfileEvidenceReadRepository files;

  public ReadProfileEvidenceHandler(IdentityQueries identity, ProfileEvidenceReadRepository files) {
    this.identity = identity;
    this.files = files;
  }

  /** The caller's current files, or every version with {@code history}. */
  // TRACE: US-S2-F12-010 AC-S2-F12-010-01
  public List<EvidenceResult> own(boolean history) {
    UUID owner = owner();
    List<EvidenceRow> rows = history ? files.history(owner) : files.current(owner);
    return rows.stream().map(EvidenceResult::of).toList();
  }

  /**
   * The bytes of one of the caller's own versions.
   *
   * @throws DomainException {@code NOT_FOUND} for any version that is not the caller's, exactly as
   *     for one that does not exist (AC-S2-F12-010-03)
   */
  // TRACE: US-S2-F12-010 AC-S2-F12-010-03
  public EvidenceContent ownContent(UUID fileId) {
    return content(owner(), fileId).orElseThrow(DomainException::notFound);
  }

  // TRACE: US-S2-F12-010 AC-S2-F12-010-02
  @Override
  @Transactional
  public List<EvidenceFile> asOf(UUID accountId, Instant at) {
    Objects.requireNonNull(accountId, "accountId");
    Objects.requireNonNull(at, "at");
    // Serialize with an in-flight upload or withdrawal, so the answer never changes afterwards.
    files.lockStudentForShare(accountId);
    return files.asOf(accountId, at).stream()
        .map(row ->
            new EvidenceFile(
                row.fileId(),
                row.slot(),
                row.version(),
                row.contentType(),
                row.sizeBytes(),
                row.sha256(),
                row.uploadedAt()))
        .toList();
  }

  // TRACE: US-S2-F12-010 AC-S2-F12-010-03
  @Override
  public Optional<EvidenceContent> content(UUID accountId, UUID fileId) {
    Objects.requireNonNull(accountId, "accountId");
    Objects.requireNonNull(fileId, "fileId");
    Optional<EvidenceContentRow> row = files.content(accountId, fileId);
    return row.map(r -> new EvidenceContent(r.fileId(), r.contentType(), r.content()));
  }

  private UUID owner() {
    return identity.current().orElseThrow(ProfileErrors::notSignedIn).accountId();
  }
}
