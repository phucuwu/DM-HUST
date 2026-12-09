package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.time.Instant;
import java.util.*;

public interface OutcomeFeedReadRepository {
  enum Stream {
    NOTICE,
    READINESS
  }

  record Entry(
      long position,
      UUID eventId,
      String kind,
      UUID studentAccountId,
      String recordType,
      String recordRef,
      Instant recordedAt,
      UUID correctsEventId,
      long financeRevision) {}

  record Page(List<Entry> events, long highestPosition) {
    public Page {
      events = List.copyOf(events);
    }
  }

  Page readAfter(Stream stream, long position, int limit);
}
