package vn.edu.hust.dmhust.modules.accommodation.application.port.read;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyEvent;

/** Reads the residency history in the caller's transaction. */
public interface ResidencyEventReadRepository {

  /**
   * The history of the assignment in the order recorded: its own events, and the corrections and
   * reversals of a move it is one side of.
   */
  List<ResidencyEvent> historyOf(UUID assignmentId);

  /**
   * The rooms each known event affects: its assignment's, the other side's of a move, and those of
   * the event a correction or reversal is about.
   */
  Map<UUID, Set<UUID>> roomsOf(Collection<UUID> eventIds);
}
