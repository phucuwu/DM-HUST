package vn.edu.hust.dmhust.modules.finance.contract;

import java.time.Instant;
import java.util.*;

/**
 * Read-only v1 snapshot offer. Producer joins the caller's transaction and acquires no earlier
 * locks.
 */
public interface EffectiveHousingFactsPort {
  HousingFactsBatch readFacts(
      Set<UUID> roomIds, Instant from, Instant toExclusive, Map<UUID, String> expectedRevisions);
}
