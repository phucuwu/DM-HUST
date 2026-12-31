package vn.edu.hust.dmhust.modules.housing.application.roomtype;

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
import vn.edu.hust.dmhust.modules.housing.application.port.read.RentHistoryRow;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeReadRepository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.ScheduleReadRepository;
import vn.edu.hust.dmhust.modules.housing.domain.HousingError;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

/** What a Housing Manager sees before scheduling a rent change (PR-RT-01, steps 1, 3 and 4). */
@Service
public class ReadRentChangeHandler {

  private final HousingActor actor;
  private final RoomTypeReadRepository types;
  private final ScheduleReadRepository schedules;
  private final ScheduleDates dates;

  public ReadRentChangeHandler(
      HousingActor actor,
      RoomTypeReadRepository types,
      ScheduleReadRepository schedules,
      ScheduleDates dates) {
    this.actor = actor;
    this.types = types;
    this.schedules = schedules;
    this.dates = dates;
  }

  // TRACE: US-S1-F04-009 AC-S1-F04-009-01 BR-RT-01 BR-RT-06 BR-RT-17
  @Transactional(readOnly = true)
  public RentChangesResult read(UUID roomTypeId) {
    actor.require(Operation.ROOM_TYPE_SCHEDULE_RENT);
    LocalDate today = dates.today();
    types.roomType(roomTypeId, today).orElseThrow(HousingError.NOT_FOUND::exception);
    List<RentHistoryRow> rows = schedules.rents(roomTypeId);
    List<ScheduleStatus> statuses =
        ScheduleStatus.of(rows.stream().map(RentHistoryRow::effectiveFrom).toList(), today);
    List<RentChangesResult.Entry> entries =
        IntStream.range(0, rows.size())
            .mapToObj(i ->
                new RentChangesResult.Entry(
                    rows.get(i).monthlyRent(), rows.get(i).effectiveFrom(), statuses.get(i)))
            .toList();
    if (statuses.contains(ScheduleStatus.PENDING)) {
      return new RentChangesResult(entries, null, null);
    }
    NextDate next = dates.forRent(roomTypeId);
    return new RentChangesResult(entries, next.effectiveFrom(), next.latestBilledMonth());
  }
}
