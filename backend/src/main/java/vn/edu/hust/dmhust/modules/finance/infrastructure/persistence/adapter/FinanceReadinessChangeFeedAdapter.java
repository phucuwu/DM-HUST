package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.util.Optional;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.finance.application.port.read.OutcomeFeedReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.*;

@Component
public class FinanceReadinessChangeFeedAdapter implements FinanceReadinessChangeFeed {
  private final OutcomeFeedReadRepository read;

  public FinanceReadinessChangeFeedAdapter(OutcomeFeedReadRepository read) {
    this.read = read;
  }

  // TRACE: US-S2-F15-009 AC-S2-F15-009-03
  @Override
  public ReadinessPage readAfter(long position, int limit) {
    var page = read.readAfter(OutcomeFeedReadRepository.Stream.READINESS, position, limit);
    var events =
        page.events().stream()
            .map(r ->
                new ReadinessEvent(
                    r.position(),
                    r.eventId().toString(),
                    r.kind(),
                    r.studentAccountId(),
                    r.financeRevision(),
                    r.recordedAt(),
                    Optional.ofNullable(r.correctsEventId()).map(Object::toString)))
            .toList();
    return new ReadinessPage(events, page.highestPosition());
  }
}
