package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

/** Finance facts for trusted authorized readers and source-correction commands. */
public interface ReadingReadRepository {
  Optional<Current> find(UUID id);

  Optional<Page> history(UUID id, int page, int size);

  record Revision(
      UUID id,
      long revision,
      BigDecimal value,
      Instant observedAt,
      UUID evidenceReference,
      Instant recordedAt,
      UUID actorId,
      UUID sourceCorrectionId) {}

  record Current(
      UUID id, UUID meterId, String unit, Instant acceptedAt, UUID importId, Revision revision) {}

  record Page(UUID readingId, List<Revision> revisions, long total, int page, int size) {
    public Page {
      revisions = List.copyOf(revisions);
    }
  }
}
