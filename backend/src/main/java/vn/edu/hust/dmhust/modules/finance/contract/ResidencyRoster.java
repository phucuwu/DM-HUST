package vn.edu.hust.dmhust.modules.finance.contract;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The answer of {@link ResidencyRosterPort}: the segments of every requested room, and per room its
 * coverage and its roster revision. Each segment's {@code revision} is its stay's revision.
 */
public record ResidencyRoster(
    List<ResidencySegment> segments, Map<UUID, Coverage> coverage, Map<UUID, String> revisions) {
  public ResidencyRoster {
    segments = List.copyOf(segments);
    coverage = Map.copyOf(coverage);
    revisions = Map.copyOf(revisions);
    if (!coverage.keySet().equals(revisions.keySet()))
      throw new IllegalArgumentException("Roster coverage and revisions name different rooms");
    for (var segment : segments)
      if (!coverage.containsKey(segment.roomId()))
        throw new IllegalArgumentException("Roster segment of a room that was not asked for");
  }
}
