package vn.edu.hust.dmhust.modules.accommodation.infrastructure.housing;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.ReadRoomAssignmentHandler;
import vn.edu.hust.dmhust.modules.housing.contract.RoomReservationProbe;

/**
 * Accommodation answers housing's reservation question from the table it owns (research R1, R5).
 * Housing calls it after locking the room, in the same transaction.
 */
@Component
public class RoomReservationProbeAdapter implements RoomReservationProbe {

  private final ReadRoomAssignmentHandler reservations;

  public RoomReservationProbeAdapter(ReadRoomAssignmentHandler reservations) {
    this.reservations = reservations;
  }

  // TRACE: US-S1-F04-008 AC-S1-F04-008-02 BR-RM-06 BR-RM-49
  // TRACE: US-S1-F04-008 AC-S1-F04-008-10 BR-RM-06 BR-RM-49
  // TRACE: US-S1-F04-008 AC-S1-F04-008-11 BR-RM-06 BR-RM-49
  // TRACE: US-S2-F14-009 AC-S2-F14-009-05 BR-RM-06 BR-RM-49
  @Override
  public boolean hasBlockingReservation(UUID roomId, LocalDate today) {
    return reservations.hasBlockingReservation(roomId, today);
  }

  // TRACE: US-S1-F04-009 AC-S1-F04-009-02 BR-RM-43
  @Override
  public int peakReservations(UUID roomId, LocalDate from) {
    return reservations.peakReservations(roomId, from);
  }
}
