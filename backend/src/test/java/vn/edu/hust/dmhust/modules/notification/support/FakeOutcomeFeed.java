package vn.edu.hust.dmhust.modules.notification.support;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.notification.contract.OutcomeEvent;
import vn.edu.hust.dmhust.modules.notification.contract.OutcomePage;

/**
 * Test-scope producer double (never in a production profile): an append-only list with gapless
 * positions, as contracts N-01 and N-02 require of the real feeds.
 */
public class FakeOutcomeFeed {

  private final List<OutcomeEvent> events = new ArrayList<>();

  /** Publishes one outcome and returns its event id. */
  public synchronized String publish(
      String kind, UUID student, String recordType, String recordRef) {
    return append(kind, student, recordType, recordRef, Optional.empty());
  }

  /** Publishes a correction of {@code correctedEventId}. */
  public synchronized String publishCorrection(
      String kind, UUID student, String recordType, String recordRef, String correctedEventId) {
    return append(kind, student, recordType, recordRef, Optional.of(correctedEventId));
  }

  public synchronized OutcomePage readAfter(long position, int limit) {
    List<OutcomeEvent> page =
        events.stream().filter(e -> e.position() > position).limit(limit).toList();
    long highest = page.isEmpty() ? position : page.get(page.size() - 1).position();
    return new OutcomePage(page, highest);
  }

  private String append(
      String kind, UUID student, String recordType, String recordRef, Optional<String> corrects) {
    long position = events.size() + 1L;
    String eventId = "evt-" + UUID.randomUUID();
    events.add(
        new OutcomeEvent(
            position,
            eventId,
            kind,
            student,
            recordType,
            recordRef,
            Instant.parse("2026-12-01T03:00:00Z").plusSeconds(position),
            corrects));
    return eventId;
  }
}
