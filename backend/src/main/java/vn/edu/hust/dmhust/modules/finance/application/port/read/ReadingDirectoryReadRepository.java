package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

/** Current and immutable reading views with actual retained correction metadata. */
public interface ReadingDirectoryReadRepository {
  record Query(UUID meterId, Instant from, Instant to, int page, int size, String sort) {
    public Query {
      if (page < 0
          || size < 1
          || size > 100
          || !Set.of("observedAt,desc", "observedAt,asc", "id,asc").contains(sort)
          || (from != null && from.getNano() % 1000 != 0)
          || (to != null && to.getNano() % 1000 != 0)
          || (from != null && to != null && from.isAfter(to)))
        throw new IllegalArgumentException("Invalid reading directory query");
    }
  }

  record Revision(
      UUID id,
      UUID readingId,
      UUID meterId,
      Instant observedAt,
      BigDecimal value,
      String unit,
      long revision,
      Instant recordedAt,
      String supersedesRevision,
      UUID sourceCorrectionId,
      String reason) {}

  record Page(UUID readingId, List<Revision> items, long total, int page, int size) {
    public Page {
      items = List.copyOf(items);
    }
  }

  Page page(Query query);

  Optional<Page> history(UUID id, int page, int size);
}
