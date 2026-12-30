package vn.edu.hust.dmhust.modules.finance.application.evidence;

import java.util.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.EvidenceReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.EvidenceRow;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;

public final class ReadEvidenceHandler {
  private final EvidenceReadRepository evidence;

  public ReadEvidenceHandler(EvidenceReadRepository evidence) {
    this.evidence = Objects.requireNonNull(evidence);
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public Optional<FinanceEvidence> content(UUID id) {
    return read(id).map(Verified::value);
  }

  public record Verified(EvidenceRow metadata, FinanceEvidence value) {}

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public Optional<EvidenceRow> metadata(UUID id) {
    Objects.requireNonNull(id);
    Optional<EvidenceReadRepository.EvidenceIntegrity> loaded;
    try {
      loaded = evidence.findWithIntegrity(id);
    } catch (IllegalArgumentException error) {
      throw new IllegalStateException("Invalid retained evidence facts", error);
    }
    if (loaded.isEmpty()) return Optional.empty();
    var integrity = loaded.get();
    var row = integrity.metadata();
    validateMetadata(row);
    if (row.sizeBytes() < 1
        || row.sizeBytes() > FinanceEvidence.MAX_BYTES
        || !FinanceEvidence.isAllowedMediaType(row.mediaType()))
      throw new IllegalStateException("Invalid retained evidence facts");
    if (!integrity.hasContent()) throw new IllegalStateException("Missing retained evidence bytes");
    if (!id.equals(row.id())
        || !row.sha256().equals(integrity.actualSha256())
        || integrity.actualSizeBytes() != row.sizeBytes())
      throw new IllegalStateException("Retained evidence integrity mismatch");
    return Optional.of(row);
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public Optional<Verified> read(UUID id) {
    var metadata = evidence.find(Objects.requireNonNull(id));
    if (metadata.isEmpty()) return Optional.empty();
    var row = metadata.get();
    validateMetadata(row);
    var bytes =
        evidence
            .content(id)
            .orElseThrow(() -> new IllegalStateException("Missing retained evidence bytes"));
    FinanceEvidence result;
    try {
      result =
          FinanceEvidence.create(
              row.id(), row.kind(), row.mediaType(), bytes, row.actorId(), row.createdAt());
    } catch (IllegalArgumentException error) {
      throw new IllegalStateException("Invalid retained evidence facts", error);
    }
    if (!id.equals(result.id())
        || !result.sha256().equals(row.sha256())
        || result.sizeBytes() != row.sizeBytes())
      throw new IllegalStateException("Retained evidence integrity mismatch");
    return Optional.of(new Verified(row, result));
  }

  private static void validateMetadata(EvidenceRow row) {
    if (row.id() == null
        || row.kind() == null
        || row.mediaType() == null
        || row.actorId() == null
        || row.createdAt() == null
        || row.sha256() == null)
      throw new IllegalStateException("Incomplete retained evidence metadata");
  }
}
