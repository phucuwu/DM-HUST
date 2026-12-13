package vn.edu.hust.dmhust.modules.finance.contract;

import java.util.List;

public record OutcomePage(List<OutcomeEvent> events, long highestPosition) {
  public OutcomePage {
    events = List.copyOf(events);
    if (highestPosition < 0) throw new IllegalArgumentException("Invalid cursor");
  }
}
