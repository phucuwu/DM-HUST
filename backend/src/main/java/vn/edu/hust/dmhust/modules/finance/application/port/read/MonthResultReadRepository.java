package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.time.*;
import java.util.*;

/** Finance-owned month-result projection and paginated immutable revision history. */
public interface MonthResultReadRepository {
  record Revision(
      UUID id,
      long revision,
      String state,
      String basisJson,
      String sourceCoverageJson,
      Instant recordedAt,
      UUID actorId,
      UUID sourceCorrectionId) {}

  record Current(
      UUID id,
      UUID studentAccountId,
      LocalDate billingMonth,
      String state,
      long historyCount,
      Optional<UUID> originalInvoiceId,
      Revision currentRevision) {}

  record Page(UUID resultId, List<Revision> revisions, long total, int page, int size) {
    public Page {
      revisions = List.copyOf(revisions);
    }
  }

  Optional<Current> find(UUID resultId);

  Optional<Page> history(UUID resultId, int page, int size);
}
