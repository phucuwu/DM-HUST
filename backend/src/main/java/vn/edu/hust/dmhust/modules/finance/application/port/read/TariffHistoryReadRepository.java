package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/** Own Finance history only. The caller authorizes operation/resource scope before access. */
public interface TariffHistoryReadRepository {
  Optional<Page> read(UUID tariffId, int page, int size);

  record Revision(
      UUID id,
      long revision,
      String action,
      BigDecimal unitPrice,
      LocalDate effectiveMonth,
      Instant recordedAt,
      UUID actorId,
      UUID sourceCorrectionId,
      String reason) {}

  record Page(UUID tariffId, List<Revision> revisions, long total, int page, int size) {
    public Page {
      revisions = List.copyOf(revisions);
    }
  }
}
