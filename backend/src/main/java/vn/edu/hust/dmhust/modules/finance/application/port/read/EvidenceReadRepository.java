package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;

/** Finance-owned snapshot only; callers must check operation and resource authorization first. */
public interface EvidenceReadRepository {
  record EvidenceIntegrity(
      EvidenceRow metadata, boolean hasContent, int actualSizeBytes, String actualSha256) {}

  Optional<EvidenceRow> find(UUID id);

  Optional<byte[]> content(UUID id);

  /**
   * Returns metadata alongside stored size and SHA-256 without forcing callers to materialize the
   * full content bytes.
   */
  default Optional<EvidenceIntegrity> findWithIntegrity(UUID id) {
    var metadata = find(id);
    if (metadata.isEmpty()) return Optional.empty();
    var row = metadata.get();
    var bytes = content(id);
    if (bytes.isEmpty()) {
      return Optional.of(new EvidenceIntegrity(row, false, 0, null));
    }
    var data = bytes.get();
    FinanceEvidence.validateUtf8(data);
    return Optional.of(
        new EvidenceIntegrity(row, true, data.length, FinanceEvidence.sha256Hex(data)));
  }
}
