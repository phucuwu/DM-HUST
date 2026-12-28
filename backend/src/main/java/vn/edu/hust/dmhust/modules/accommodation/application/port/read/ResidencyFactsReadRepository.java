package vn.edu.hust.dmhust.modules.accommodation.application.port.read;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** The query behind contract C-09. It takes no lock. */
public interface ResidencyFactsReadRepository {

  /** A stay with its current revision and the time of its last recorded event. */
  record StayFact(
      UUID stayId, UUID studentAccountId, long revision, Instant recordedAt, Residence residence) {}

  /** One room of a stay. {@code checkedOutAt} is null while the student lives there. */
  record Residence(
      UUID assignmentId,
      UUID roomId,
      Instant effectiveStartAt,
      Instant checkedInAt,
      Instant checkedOutAt) {}

  /**
   * One row for each room that a stay of {@code studentIds}, never empty, holds or occupies during
   * {@code [from, until)}, in time order, and one for each stay of {@code expectedStays} without
   * such a room, whoever its student is; the residence is then null. Reversed moves are left out.
   */
  List<StayFact> factsOf(
      Set<UUID> studentIds, Set<UUID> expectedStays, Instant from, Instant until);
}
