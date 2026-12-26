package vn.edu.hust.dmhust.modules.accommodation.application.port.read;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.ReservationInterval;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomReservation;

/** Who holds or held a bed when, for the checks of a command that already holds its locks. */
public interface PresenceReadRepository {

  /**
   * The beds other students take in the room after {@code from}: reservations, residents and, up to
   * their departure, residents who have left. A command may take effect in the past, so the last
   * ones count too.
   */
  List<RoomReservation> othersIn(UUID roomId, UUID studentAccountId, Instant from);

  /** Whether another assignment of the student reserves an instant of {@code interval}. */
  boolean reservedElsewhere(UUID studentAccountId, ReservationInterval interval, Set<UUID> except);

  /** Whether the student lived in another assignment at an instant of {@code interval}. */
  boolean residentElsewhere(UUID studentAccountId, ReservationInterval interval, Set<UUID> except);
}
