package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.finance.domain.Sha256;

/** Finance-owned snapshot only; callers must check operation and resource authorization first. */
public interface EvidenceReadRepository {
  record EvidenceIntegrity(
      EvidenceRow metadata, boolean hasContent, int actualSizeBytes, String actualSha256) {}

  Optional<EvidenceRow> find(UUID id);

  Optional<byte[]> content(UUID id);

  /**
   * Returns metadata with the size and SHA-256 of the stored bytes. The bytes are read because a
   * retained row must also still be valid UTF-8 before its metadata is served.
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
    return Optional.of(new EvidenceIntegrity(row, true, data.length, Sha256.hex(data)));
  }
}
