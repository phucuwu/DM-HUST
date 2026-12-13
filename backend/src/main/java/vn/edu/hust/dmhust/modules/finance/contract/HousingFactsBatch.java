package vn.edu.hust.dmhust.modules.finance.contract;

import java.util.*;

public record HousingFactsBatch(
    List<RentSegment> segments, Map<UUID, Coverage> coverage, Map<UUID, String> revisions) {
  public HousingFactsBatch {
    segments = List.copyOf(segments);
    coverage = Map.copyOf(coverage);
    revisions = Map.copyOf(revisions);
  }
}
