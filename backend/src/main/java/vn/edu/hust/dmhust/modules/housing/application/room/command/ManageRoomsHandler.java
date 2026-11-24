package vn.edu.hust.dmhust.modules.housing.application.room.command;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.housing.application.HousingActor;
import vn.edu.hust.dmhust.modules.housing.application.HousingVersions;
import vn.edu.hust.dmhust.modules.housing.application.HousingViews.RoomView;
import vn.edu.hust.dmhust.modules.housing.application.Outcome;
import vn.edu.hust.dmhust.modules.housing.contract.RoomReservationProbe;
import vn.edu.hust.dmhust.modules.housing.domain.CapacityVersion;
import vn.edu.hust.dmhust.modules.housing.domain.Changes;
import vn.edu.hust.dmhust.modules.housing.domain.HousingError;
import vn.edu.hust.dmhust.modules.housing.domain.HousingRuleException;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;
import vn.edu.hust.dmhust.modules.housing.domain.Room;
import vn.edu.hust.dmhust.modules.housing.domain.RoomStatus;
import vn.edu.hust.dmhust.modules.housing.domain.entity.BuildingEntity;
import vn.edu.hust.dmhust.modules.housing.domain.entity.RoomEntity;
import vn.edu.hust.dmhust.modules.housing.domain.entity.RoomTypeEntity;
import vn.edu.hust.dmhust.modules.housing.domain.entity.TypeAssociationEntity;
import vn.edu.hust.dmhust.modules.housing.domain.repository.read.HousingReadRepository;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.BuildingWriteRepository;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.HousingWrite;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.RoomTypeWriteRepository;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.RoomWriteRepository;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * Room operations (US-S1-F04-006 to 008; Room v0.4 PR-RM-01 to 03; ERD v1 §11.1). Only a Housing
 * Manager may call them. Locks are taken in the global order building, room type, room, and every
 * guard is read after them.
 */
@Service
public class ManageRoomsHandler {

  static final String TARGET = "ROOM";

  private final HousingActor actor;
  private final BuildingWriteRepository buildings;
  private final RoomTypeWriteRepository types;
  private final RoomWriteRepository rooms;
  private final HousingReadRepository queries;
  private final RoomReservationProbe reservations;
  private final HousingWrite write;
  private final AuditRecorder audit;
  private final BusinessCalendar calendar;
  private final Clock clock;

  public ManageRoomsHandler(
      HousingActor actor,
      BuildingWriteRepository buildings,
      RoomTypeWriteRepository types,
      RoomWriteRepository rooms,
      HousingReadRepository queries,
      RoomReservationProbe reservations,
      HousingWrite write,
      AuditRecorder audit,
      BusinessCalendar calendar,
      Clock clock) {
    this.actor = actor;
    this.buildings = buildings;
    this.types = types;
    this.rooms = rooms;
    this.queries = queries;
    this.reservations = reservations;
    this.write = write;
    this.audit = audit;
    this.calendar = calendar;
    this.clock = clock;
  }

  /**
   * Building {@code FOR SHARE}, then room type {@code FOR SHARE}; checks; the latest capacity
   * version re-read under the type lock; the room and its initial association, effective today, in
   * one transaction (data-model.md §5).
   */
  // TRACE: US-S1-F04-006 AC-S1-F04-006-01 BR-RM-02 BR-RM-03 BR-RM-38 BR-RM-39 BR-RT-19
  // TRACE: US-S1-F04-006 AC-S1-F04-006-02 BR-RM-03
  // TRACE: US-S1-F04-006 AC-S1-F04-006-03 BR-RM-03
  // TRACE: US-S1-F04-006 AC-S1-F04-006-05 BR-RM-52 BR-RT-34
  // TRACE: US-S1-F04-006 AC-S1-F04-006-06 BR-RM-02
  // TRACE: US-S1-F04-001 AC-S1-F04-001-06
  // TRACE: US-S1-F04-006 AC-S1-F04-006-07
  // TRACE: US-S1-F04-006 AC-S1-F04-006-09
  public RoomView create(UUID buildingId, String floor, String roomNumber, UUID roomTypeId) {
    UUID by = actor.requireHousingManager();
    return write.run(() -> {
      BuildingEntity building =
          buildings.findForShare(buildingId).orElseThrow(() -> missing("buildingId"));
      RoomTypeEntity type = types.findForShare(roomTypeId).orElseThrow(() -> missing("roomTypeId"));
      Room room =
          Room.create(UUID.randomUUID(), building.toDomain(), floor, roomNumber, type.toDomain());
      if (queries.roomNumberTaken(buildingId, room.roomNumber(), room.id())) {
        throw new HousingRuleException(HousingError.ROOM_NUMBER_TAKEN);
      }
      CapacityVersion latest =
          types
              .latestCapacityVersion(roomTypeId)
              .orElseThrow(IllegalStateException::new)
              .toDomain();
      LocalDate today = calendar.today();
      Instant now = clock.instant();
      RoomEntity entity = RoomEntity.created(room, by, now);
      write.persist(entity);
      write.persist(
          new TypeAssociationEntity(
              UUID.randomUUID(), room.id(), roomTypeId, latest.id(), today, by, now));
      write.flush();
      Map<String, Object> values = new LinkedHashMap<>();
      values.put("buildingId", buildingId.toString());
      values.put("floor", room.floor().text());
      values.put("roomNumber", room.roomNumber());
      values.put("status", room.status().name());
      values.put("roomTypeId", roomTypeId.toString());
      values.put("capacityVersion", latest.versionNumber());
      values.put("effectiveFrom", today.toString());
      audit.record(
          AuditEntry.byUser(by, "ROOM_CREATED", TARGET, room.id().toString(), null, values));
      return view(entity, today);
    });
  }

  // TRACE: US-S1-F04-007 AC-S1-F04-007-01 BR-RM-03 BR-RM-38
  // TRACE: US-S1-F04-007 AC-S1-F04-007-02 BR-RM-35
  // TRACE: US-S1-F04-007 AC-S1-F04-007-03 BR-RM-39 BR-RM-42
  // TRACE: US-S1-F04-007 AC-S1-F04-007-04
  // TRACE: US-S1-F04-007 AC-S1-F04-007-05
  public Outcome<RoomView> update(UUID id, Long version, String roomNumber) {
    UUID by = actor.requireHousingManager();
    return write.run(() -> {
      RoomEntity entity =
          rooms
              .findForUpdate(id)
              .orElseThrow(() -> new HousingRuleException(HousingError.NOT_FOUND));
      HousingVersions.requireVersion(entity.getVersion(), version);
      Room room = entity.toDomain();
      // An omitted number leaves the room unchanged (contract §Edits).
      Changes changes = roomNumber == null ? new Changes() : room.renumber(roomNumber);
      LocalDate today = calendar.today();
      if (changes.isEmpty()) {
        return Outcome.unchanged(view(entity, today));
      }
      if (queries.roomNumberTaken(entity.getBuildingId(), room.roomNumber(), id)) {
        throw new HousingRuleException(HousingError.ROOM_NUMBER_TAKEN);
      }
      entity.apply(room, by, clock.instant());
      write.flush();
      audit.record(
          AuditEntry.byUser(
              by, "ROOM_UPDATED", TARGET, id.toString(), changes.oldValues(), changes.newValues()));
      return Outcome.changed(view(entity, today));
    });
  }

  /**
   * Building {@code FOR SHARE}, then room {@code FOR UPDATE}; the transition table; for INACTIVE,
   * the reservation guard; out of INACTIVE, an Active building (BQ-18). Status never follows
   * occupancy: a full room stays AVAILABLE (BR-RM-01, BR-RM-40).
   */
  // TRACE: US-S1-F04-008 AC-S1-F04-008-01 BR-RM-08 BR-RM-09 BR-RM-38
  // TRACE: US-S1-F04-008 AC-S1-F04-008-02 BR-RM-06 BR-RM-49
  // TRACE: US-S1-F04-008 AC-S1-F04-008-03 BR-RM-50 BR-RM-51
  // TRACE: US-S1-F04-008 AC-S1-F04-008-04 BR-RM-38
  // TRACE: US-S1-F04-008 AC-S1-F04-008-05 BR-RM-38
  // TRACE: US-S1-F04-008 AC-S1-F04-008-08 BR-RM-01 BR-RM-40
  // TRACE: US-S1-F04-008 AC-S1-F04-008-10 BR-RM-06 BR-RM-49
  // TRACE: US-S1-F04-008 AC-S1-F04-008-11 BR-RM-06 BR-RM-49
  public Outcome<RoomView> changeStatus(UUID id, RoomStatus target) {
    UUID by = actor.requireHousingManager();
    return write.run(() -> {
      UUID buildingId =
          rooms.buildingOf(id).orElseThrow(() -> new HousingRuleException(HousingError.NOT_FOUND));
      BuildingEntity building =
          buildings
              .findForShare(buildingId)
              .orElseThrow(() -> new HousingRuleException(HousingError.NOT_FOUND));
      RoomEntity entity =
          rooms
              .findForUpdate(id)
              .orElseThrow(() -> new HousingRuleException(HousingError.NOT_FOUND));
      LocalDate today = calendar.today();
      Room room = entity.toDomain();
      Changes changes =
          room.changeStatus(
              target,
              building.getStatus() == RecordStatus.ACTIVE,
              () -> reservations.hasBlockingReservation(id, today));
      if (changes.isEmpty()) {
        return Outcome.unchanged(view(entity, today));
      }
      entity.apply(room, by, clock.instant());
      write.flush();
      audit.record(
          AuditEntry.byUser(
              by,
              "ROOM_STATUS_CHANGED",
              TARGET,
              id.toString(),
              changes.oldValues(),
              changes.newValues()));
      return Outcome.changed(view(entity, today));
    });
  }

  private static HousingRuleException missing(String field) {
    return new HousingRuleException(
        HousingError.REFERENCE_NOT_FOUND, field, HousingError.REFERENCE_NOT_FOUND.message());
  }

  private RoomView view(RoomEntity entity, LocalDate today) {
    HousingReadRepository.RoomTypeAt type =
        queries.roomTypeAt(entity.getId(), today).orElseThrow(IllegalStateException::new);
    return new RoomView(
        entity.getId(),
        entity.getBuildingId(),
        queries.buildingCode(entity.getBuildingId()),
        entity.getFloor(),
        entity.getRoomNumber(),
        entity.getStatus(),
        type.roomTypeId(),
        type.roomTypeName(),
        type.capacityVersion(),
        type.bedCapacity(),
        type.monthlyRent(),
        entity.getVersion());
  }
}
