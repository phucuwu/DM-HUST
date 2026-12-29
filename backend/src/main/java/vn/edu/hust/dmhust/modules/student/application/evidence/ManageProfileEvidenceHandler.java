package vn.edu.hust.dmhust.modules.student.application.evidence;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.student.application.ProfileAudit;
import vn.edu.hust.dmhust.modules.student.application.error.ProfileErrors;
import vn.edu.hust.dmhust.modules.student.application.port.read.EvidenceRow;
import vn.edu.hust.dmhust.modules.student.application.port.read.ProfileEvidenceReadRepository;
import vn.edu.hust.dmhust.modules.student.contract.ProfileEvidenceChanged;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.ProfileEvidenceWriteRepository;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.ProfileEvidenceWriteRepository.CurrentVersion;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * A student's own supporting files (S2-F12 slice S9, AC-S2-F12-010-01). Adding to a slot that has a
 * current version replaces it: the old version is kept, marked superseded. Removing marks the
 * current version removed. Versions are never altered otherwise and never deleted. Changes of one
 * student serialize on the {@code student} row.
 */
@Service
public class ManageProfileEvidenceHandler {

  public static final String ADDED_EVENT = "PROFILE_EVIDENCE_ADDED";
  public static final String REMOVED_EVENT = "PROFILE_EVIDENCE_REMOVED";

  /** The largest file accepted, 5 MB ([DEC12] L-3). */
  public static final int MAX_BYTES = 5 * 1024 * 1024;

  /** Stored versions per account, withdrawn and superseded ones included. */
  public static final int MAX_STORED_VERSIONS = 20;

  /** Stored bytes per account across every version. */
  public static final long MAX_STORED_BYTES = 50L * 1024 * 1024;

  private static final Pattern SLOT = Pattern.compile("[A-Za-z0-9_-]{1,40}");

  private final IdentityQueries identity;
  private final ProfileEvidenceWriteRepository files;
  private final ProfileEvidenceReadRepository reads;
  private final AuditRecorder audit;
  private final List<ProfileEvidenceChanged> listeners;
  private final TransactionTemplate transaction;
  private final Clock clock;

  public ManageProfileEvidenceHandler(
      IdentityQueries identity,
      ProfileEvidenceWriteRepository files,
      ProfileEvidenceReadRepository reads,
      AuditRecorder audit,
      List<ProfileEvidenceChanged> listeners,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.identity = identity;
    this.files = files;
    this.reads = reads;
    this.audit = audit;
    this.listeners = List.copyOf(listeners);
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  /**
   * Adds a file to a slot of the caller's own profile, or replaces the slot's current file.
   *
   * @throws DomainException {@code VALIDATION_FAILED} for a bad slot, an empty or oversized file,
   *     or a type other than PDF, JPEG or PNG (detected from the bytes); {@code NOT_FOUND} when the
   *     caller has no profile yet
   */
  // TRACE: US-S2-F12-010 AC-S2-F12-010-01
  public EvidenceResult upload(String slot, byte[] content) {
    UUID student = owner();
    String name = slot(slot);
    if (content == null || content.length == 0) {
      throw ProfileErrors.invalid("file", "REQUIRED", "Is required.");
    }
    if (content.length > MAX_BYTES) {
      throw ProfileErrors.invalid("file", "TOO_LARGE", "Is larger than 5 MB.");
    }
    String type =
        EvidenceType.detect(content)
            .orElseThrow(() ->
                ProfileErrors.invalid("file", "UNSUPPORTED_TYPE", "Is not a PDF, JPEG or PNG."));
    String sha256 = sha256(content);
    byte[] stored = content.clone();
    return transaction.execute(status -> {
      if (!files.lockStudent(student)) {
        throw DomainException.notFound();
      }
      // Every version is kept, so bound what one account can store (A's decision of 2026-12-13,
      // to be confirmed by the BA and lead): checked under the student lock, so it is atomic.
      ProfileEvidenceWriteRepository.StoredTotals totals = files.storedTotals(student);
      if (totals.versions() + 1 > MAX_STORED_VERSIONS
          || totals.bytes() + stored.length > MAX_STORED_BYTES) {
        throw ProfileErrors.evidenceQuotaExceeded();
      }
      Instant now = now();
      Optional<CurrentVersion> current = files.current(student, name);
      current.ifPresent(c -> files.supersede(c.fileId(), now));
      int version = files.lastVersion(student, name) + 1;
      UUID fileId = UUID.randomUUID();
      files.store(fileId, student, name, version, type, stored, sha256, now);
      Map<String, Object> values = new LinkedHashMap<>();
      values.put("fileId", fileId.toString());
      values.put("slot", name);
      values.put("version", version);
      values.put("contentType", type);
      values.put("sizeBytes", stored.length);
      values.put("sha256", sha256);
      audit.record(
          AuditEntry.byUser(
              student,
              ADDED_EVENT,
              ProfileAudit.TARGET,
              student.toString(),
              current
                  .map(c -> Map.<String, Object>of("slot", name, "version", c.version()))
                  .orElse(null),
              values));
      listeners.forEach(l -> l.changed(student, name, now));
      return EvidenceResult.of(one(student, fileId));
    });
  }

  /**
   * Removes the current file of a slot; the version stays in the history.
   *
   * @throws DomainException {@code NOT_FOUND} when the slot has no current file
   */
  // TRACE: US-S2-F12-010 AC-S2-F12-010-01
  public void withdraw(String slot) {
    UUID student = owner();
    String name = slot(slot);
    transaction.executeWithoutResult(status -> {
      if (!files.lockStudent(student)) {
        throw DomainException.notFound();
      }
      CurrentVersion current = files.current(student, name).orElseThrow(DomainException::notFound);
      Instant now = now();
      files.retire(current.fileId(), now);
      audit.record(
          AuditEntry.byUser(
              student,
              REMOVED_EVENT,
              ProfileAudit.TARGET,
              student.toString(),
              Map.of(
                  "fileId",
                  current.fileId().toString(),
                  "slot",
                  name,
                  "version",
                  current.version()),
              null));
      listeners.forEach(l -> l.changed(student, name, now));
    });
  }

  private UUID owner() {
    CurrentAccount account = identity.current().orElseThrow(ProfileErrors::notSignedIn);
    return account.accountId();
  }

  private EvidenceRow one(UUID student, UUID fileId) {
    List<EvidenceRow> history = reads.history(student);
    return history.stream().filter(row -> row.fileId().equals(fileId)).findFirst().orElseThrow();
  }

  private static String slot(String slot) {
    if (slot == null || !SLOT.matcher(slot).matches()) {
      throw ProfileErrors.invalid(
          "slot", "INVALID", "Is 1 to 40 letters, digits, hyphens or underscores.");
    }
    return slot;
  }

  private static String sha256(byte[] content) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is unavailable", e);
    }
  }

  private Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }
}
