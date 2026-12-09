package vn.edu.hust.dmhust.modules.finance.contract;

import java.util.List;

public record ReadinessPage(List<ReadinessEvent> events, long highestPosition) {
  public ReadinessPage {
    events = List.copyOf(events);
    if (highestPosition < 0) throw new IllegalArgumentException("Invalid cursor");
  }
}
