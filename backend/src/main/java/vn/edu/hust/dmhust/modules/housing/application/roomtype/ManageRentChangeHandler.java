package vn.edu.hust.dmhust.modules.housing.application.roomtype;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.housing.application.HousingActor;
import vn.edu.hust.dmhust.modules.housing.application.ScheduleDates;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RentHistoryRow;
import vn.edu.hust.dmhust.modules.housing.application.port.read.ScheduleReadRepository;
import vn.edu.hust.dmhust.modules.housing.domain.HousingError;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;
import vn.edu.hust.dmhust.modules.housing.domain.RentPrice;
import vn.edu.hust.dmhust.modules.housing.domain.RoomType;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.RoomTypeWriteRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;

/**
 * Schedules one final rent change of a room type (PR-RT-01). The type row is locked {@code FOR
 * UPDATE}, so two requests cannot both find no pending change.
 */
@Service
public class ManageRentChangeHandler {

  private final HousingActor actor;
  private final RoomTypeWriteRepository types;
  private final ScheduleReadRepository schedules;
  private final ScheduleDates dates;
  private final AuditRecorder audit;
  private final TransactionTemplate transaction;
  private final Clock clock;

  public ManageRentChangeHandler(
      HousingActor actor,
      RoomTypeWriteRepository types,
      ScheduleReadRepository schedules,
      ScheduleDates dates,
      AuditRecorder audit,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.actor = actor;
    this.types = types;
    this.schedules = schedules;
    this.dates = dates;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  /**
   * @param effectiveFrom the date the manager was shown; a change is final, so another computed
   *     date is refused instead of applied
   * @return false when the rent already is the current one
   */
  // TRACE: US-S1-F04-009 AC-S1-F04-009-01 BR-RT-01 BR-RT-03 BR-RT-06 BR-RT-15 BR-RT-16
  // TRACE: US-S1-F04-009 AC-S1-F04-009-01 BR-RT-17 BR-RT-20 BR-RT-24 BR-RT-32
  // TRACE: US-S1-F04-009 AC-S1-F04-009-04 BR-RT-03 BR-RT-15 BR-RT-16 BR-RT-32
  // TRACE: US-S1-F04-009 AC-S1-F04-009-07 BR-RT-17
  // TRACE: US-S2-F15-004 AC-S2-F15-004-05 BR-RT-15 BR-RT-17 BR-RT-32
  public boolean schedule(UUID roomTypeId, long monthlyRent, LocalDate effectiveFrom) {
    UUID by = actor.require(Operation.ROOM_TYPE_SCHEDULE_RENT);
    return Boolean.TRUE.equals(
        transaction.execute(status -> {
          RoomType type =
              types
                  .findForUpdate(roomTypeId)
                  .orElseThrow(HousingError.NOT_FOUND::exception)
                  .value();
          List<RentHistoryRow> rents = schedules.rents(roomTypeId);
          if (rents.stream().anyMatch(rent -> rent.effectiveFrom().isAfter(dates.today()))) {
            throw HousingError.RENT_CHANGE_PENDING.exception();
          }
          if (type.status() != RecordStatus.ACTIVE) {
            throw HousingError.ROOM_TYPE_INACTIVE.exception();
          }
          long current = rents.getLast().monthlyRent();
          if (current == monthlyRent) {
            return false;
          }
          if (!dates.forRent(roomTypeId).effectiveFrom().equals(effectiveFrom)) {
            throw HousingError.EFFECTIVE_DATE_CHANGED.exception();
          }
          types.persist(
              new RentPrice(UUID.randomUUID(), roomTypeId, monthlyRent, effectiveFrom),
              by,
              clock.instant());
          audit.record(
              AuditEntry.byUser(
                  by,
                  "ROOM_TYPE_RENT_SCHEDULED",
                  ManageRoomTypeHandler.TARGET,
                  roomTypeId.toString(),
                  Map.of("monthlyRent", current),
                  Map.of("monthlyRent", monthlyRent, "effectiveFrom", effectiveFrom.toString())));
          return true;
        }));
  }
}
