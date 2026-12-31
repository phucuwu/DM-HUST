package vn.edu.hust.dmhust.modules.housing.application.room;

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
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeChangeRow;
import vn.edu.hust.dmhust.modules.housing.application.port.read.ScheduleReadRepository;
import vn.edu.hust.dmhust.modules.housing.contract.RoomReservationProbe;
import vn.edu.hust.dmhust.modules.housing.domain.CapacityVersion;
import vn.edu.hust.dmhust.modules.housing.domain.HousingError;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;
import vn.edu.hust.dmhust.modules.housing.domain.RoomType;
import vn.edu.hust.dmhust.modules.housing.domain.TypeAssociation;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.RoomTypeWriteRepository;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.RoomWriteRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;

/**
 * Schedules one final change of a room's type (PR-RM-05). The target type is locked {@code FOR
 * SHARE}, so it is neither deactivated nor revised meanwhile, then the room {@code FOR UPDATE},
 * which every allocation, check-in and transfer also takes.
 */
@Service
public class ManageRoomTypeChangeHandler {

  private final HousingActor actor;
  private final RoomTypeWriteRepository types;
  private final RoomWriteRepository rooms;
  private final ScheduleReadRepository schedules;
  private final RoomReservationProbe reservations;
  private final ScheduleDates dates;
  private final AuditRecorder audit;
  private final TransactionTemplate transaction;
  private final Clock clock;

  public ManageRoomTypeChangeHandler(
      HousingActor actor,
      RoomTypeWriteRepository types,
      RoomWriteRepository rooms,
      ScheduleReadRepository schedules,
      RoomReservationProbe reservations,
      ScheduleDates dates,
      AuditRecorder audit,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.actor = actor;
    this.types = types;
    this.rooms = rooms;
    this.schedules = schedules;
    this.reservations = reservations;
    this.dates = dates;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  /**
   * @param effectiveFrom the date the manager was shown; a change is final, so another computed
   *     date is refused instead of applied
   * @return false when the room already has the type
   */
  // TRACE: US-S1-F04-009 AC-S1-F04-009-02 BR-RM-42 BR-RM-43 BR-RM-44 BR-RM-45 BR-RM-46
  // TRACE: US-S1-F04-009 AC-S1-F04-009-02 BR-RM-47 BR-RM-53 BR-RM-54 BR-RM-55 BR-RM-56
  // TRACE: US-S1-F04-009 AC-S1-F04-009-05 BR-RM-44 BR-RM-45 BR-RM-46 BR-RM-55
  // TRACE: US-S1-F04-009 AC-S1-F04-009-06 BR-RM-56 BR-RT-19
  // TRACE: US-S1-F04-009 AC-S1-F04-009-07 BR-RM-54
  // TRACE: US-S2-F15-004 AC-S2-F15-004-05 BR-RM-39 BR-RM-54 BR-RM-55
  public boolean schedule(UUID roomId, UUID roomTypeId, LocalDate effectiveFrom) {
    UUID by = actor.require(Operation.ROOM_SCHEDULE_TYPE_REASSIGNMENT);
    return Boolean.TRUE.equals(
        transaction.execute(status -> {
          rooms.buildingOf(roomId).orElseThrow(HousingError.NOT_FOUND::exception);
          RoomType target =
              types
                  .findForShare(roomTypeId)
                  .orElseThrow(() ->
                      HousingError.REFERENCE_NOT_FOUND.exception(
                          "roomTypeId", HousingError.REFERENCE_NOT_FOUND.message()));
          rooms.findForUpdate(roomId).orElseThrow(HousingError.NOT_FOUND::exception);
          List<RoomTypeChangeRow> history = schedules.types(roomId);
          if (history.stream().anyMatch(type -> type.effectiveFrom().isAfter(dates.today()))) {
            throw HousingError.ROOM_TYPE_CHANGE_PENDING.exception();
          }
          RoomTypeChangeRow current = history.getLast();
          if (current.roomTypeId().equals(roomTypeId)) {
            return false;
          }
          if (target.status() != RecordStatus.ACTIVE) {
            throw HousingError.ROOM_TYPE_INACTIVE.exception();
          }
          if (!dates.forRoom(roomId).effectiveFrom().equals(effectiveFrom)) {
            throw HousingError.EFFECTIVE_DATE_CHANGED.exception();
          }
          CapacityVersion capacity = types.latestCapacityVersion(roomTypeId).orElseThrow();
          if (reservations.peakReservations(roomId, effectiveFrom) > capacity.bedCapacity()) {
            throw HousingError.ROOM_CAPACITY_EXCEEDED.exception();
          }
          rooms.persist(
              new TypeAssociation(
                  UUID.randomUUID(), roomId, roomTypeId, capacity.id(), effectiveFrom),
              by,
              clock.instant());
          audit.record(
              AuditEntry.byUser(
                  by,
                  "ROOM_TYPE_CHANGE_SCHEDULED",
                  ManageRoomHandler.TARGET,
                  roomId.toString(),
                  Map.of(
                      "roomTypeId",
                      current.roomTypeId().toString(),
                      "capacityVersion",
                      current.capacityVersion()),
                  Map.of(
                      "roomTypeId",
                      roomTypeId.toString(),
                      "capacityVersion",
                      capacity.versionNumber(),
                      "effectiveFrom",
                      effectiveFrom.toString())));
          return true;
        }));
  }
}
