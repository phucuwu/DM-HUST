package vn.edu.hust.dmhust.modules.housing.contract;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Housing's question to accommodation, which owns reservations (research R1, R5). Housing declares
 * it and accommodation implements it, so housing never depends on accommodation.
 */
public interface RoomReservationProbe {

  /**
   * Whether a reservation of the room blocks it from becoming Inactive on {@code today} (ERD v1 §8,
   * revision 3.1; BR-RM-06, BR-RM-49): an ALLOCATED row whose expected end is unknown or not before
   * today, or a CHECKED_IN row whatever its dates (an overstay still blocks until checkout, S4-9).
   */
  boolean hasBlockingReservation(UUID roomId, LocalDate today);

  /**
   * The most beds of the room reserved at one time from 00:00 business time of {@code from} on
   * (BR-RM-40, BR-RM-43): ALLOCATED and CHECKED_IN rows, counted as an allocation counts them.
   */
  int peakReservations(UUID roomId, LocalDate from);
}
