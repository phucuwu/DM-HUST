package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.time.*;
import java.util.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;

/** Finance-only current source snapshot; consumers must not treat it as residency coverage. */
public interface RoomUtilitySourceReadRepository {
  record Snapshot(
      UUID roomId,
      Meter.Utility utility,
      YearMonth month,
      Instant observedAt,
      List<RoomUtilityCharge.Segment> segments,
      Map<UUID, UUID> tariffRevisions) {
    public Snapshot {
      Objects.requireNonNull(roomId);
      Objects.requireNonNull(utility);
      Objects.requireNonNull(month);
      Objects.requireNonNull(observedAt);
      segments = List.copyOf(segments);
      tariffRevisions = Map.copyOf(tariffRevisions);
    }
  }

  Snapshot read(UUID roomId, Meter.Utility utility, YearMonth month, Instant observedAt);
}
