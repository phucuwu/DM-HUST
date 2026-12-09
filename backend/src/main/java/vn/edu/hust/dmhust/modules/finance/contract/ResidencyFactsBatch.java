package vn.edu.hust.dmhust.modules.finance.contract;

import java.util.*;

public record ResidencyFactsBatch(
    List<ResidencySegment> facts, Map<UUID, Coverage> coverage, Map<UUID, String> revisions) {
  public ResidencyFactsBatch {
    facts = List.copyOf(facts);
    coverage = Map.copyOf(coverage);
    revisions = Map.copyOf(revisions);
  }
}
