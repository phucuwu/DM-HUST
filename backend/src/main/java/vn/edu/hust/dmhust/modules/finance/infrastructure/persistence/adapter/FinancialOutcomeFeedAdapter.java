package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.util.Optional;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.finance.application.port.read.OutcomeFeedReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.*;

@Component
public class FinancialOutcomeFeedAdapter implements FinancialOutcomeFeed {
  private final OutcomeFeedReadRepository read;

  public FinancialOutcomeFeedAdapter(OutcomeFeedReadRepository read) {
    this.read = read;
  }

  // TRACE: US-S2-F15-006 AC-S2-F15-006-06
  @Override
  public OutcomePage readAfter(long position, int limit) {
    var page = read.readAfter(OutcomeFeedReadRepository.Stream.NOTICE, position, limit);
    var events =
        page.events().stream()
            .map(r ->
                new OutcomeEvent(
                    r.position(),
                    r.eventId().toString(),
                    r.kind(),
                    r.studentAccountId(),
                    r.recordType(),
                    r.recordRef(),
                    r.recordedAt(),
                    Optional.ofNullable(r.correctsEventId()).map(Object::toString)))
            .toList();
    return new OutcomePage(events, page.highestPosition());
  }
}
