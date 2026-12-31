package vn.edu.hust.dmhust.modules.housing.application.room;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.housing.application.HousingActor;
import vn.edu.hust.dmhust.modules.housing.application.ScheduleDates;
import vn.edu.hust.dmhust.modules.housing.application.ScheduleDates.NextDate;
import vn.edu.hust.dmhust.modules.housing.application.ScheduleStatus;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeChangeRow;
import vn.edu.hust.dmhust.modules.housing.application.port.read.ScheduleReadRepository;
import vn.edu.hust.dmhust.modules.housing.contract.RoomReservationProbe;
import vn.edu.hust.dmhust.modules.housing.domain.HousingError;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

/** What a Housing Manager sees before changing a room's type (PR-RM-05, steps 2 to 4). */
@Service
public class ReadRoomTypeChangeHandler {

  private final HousingActor actor;
  private final ScheduleReadRepository schedules;
  private final RoomReservationProbe reservations;
  private final ScheduleDates dates;

  public ReadRoomTypeChangeHandler(
      HousingActor actor,
      ScheduleReadRepository schedules,
      RoomReservationProbe reservations,
      ScheduleDates dates) {
    this.actor = actor;
    this.schedules = schedules;
    this.reservations = reservations;
    this.dates = dates;
  }

  // TRACE: US-S1-F04-009 AC-S1-F04-009-02 BR-RM-42 BR-RM-45 BR-RM-54
  // TRACE: US-S1-F04-009 AC-S1-F04-009-06 BR-RM-56
  @Transactional(readOnly = true)
  public RoomTypeChangesResult read(UUID roomId) {
    actor.require(Operation.ROOM_SCHEDULE_TYPE_REASSIGNMENT);
    // Every room has a type from its creation on, so no row means no room.
    List<RoomTypeChangeRow> rows = schedules.types(roomId);
    if (rows.isEmpty()) {
      throw HousingError.NOT_FOUND.exception();
    }
    LocalDate today = dates.today();
    List<ScheduleStatus> statuses =
        ScheduleStatus.of(rows.stream().map(RoomTypeChangeRow::effectiveFrom).toList(), today);
    List<RoomTypeChangesResult.Entry> entries =
        IntStream.range(0, rows.size())
            .mapToObj(i -> new RoomTypeChangesResult.Entry(rows.get(i), statuses.get(i)))
            .toList();
    if (statuses.contains(ScheduleStatus.PENDING)) {
      return new RoomTypeChangesResult(entries, null, null, null);
    }
    NextDate next = dates.forRoom(roomId);
    return new RoomTypeChangesResult(
        entries,
        next.effectiveFrom(),
        next.latestBilledMonth(),
        reservations.peakReservations(roomId, next.effectiveFrom()));
  }
}
