package vn.edu.hust.dmhust.modules.housing.application.room;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.housing.application.HousingActor;
import vn.edu.hust.dmhust.modules.housing.application.HousingVersions;
import vn.edu.hust.dmhust.modules.housing.application.Outcome;
import vn.edu.hust.dmhust.modules.housing.application.port.read.BuildingReadRepository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomReadRepository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeAtRow;
import vn.edu.hust.dmhust.modules.housing.contract.RoomReservationProbe;
import vn.edu.hust.dmhust.modules.housing.domain.Building;
import vn.edu.hust.dmhust.modules.housing.domain.CapacityVersion;
import vn.edu.hust.dmhust.modules.housing.domain.Changes;
import vn.edu.hust.dmhust.modules.housing.domain.HousingError;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;
import vn.edu.hust.dmhust.modules.housing.domain.Room;
import vn.edu.hust.dmhust.modules.housing.domain.RoomStatus;
import vn.edu.hust.dmhust.modules.housing.domain.RoomType;
import vn.edu.hust.dmhust.modules.housing.domain.TypeAssociation;
import vn.edu.hust.dmhust.modules.housing.domain.Versioned;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.BuildingWriteRepository;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.RoomTypeWriteRepository;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.RoomWriteRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * Room operations (US-S1-F04-006 to 008; Room v0.4 PR-RM-01 to 03; ERD v1 §11.1). Only a Housing
 * Manager may call them. Locks are taken in the global order building, room type, room, and every
 * guard is read after them.
 */
@Service
public class ManageRoomHandler {

  static final String TARGET = "ROOM";

  private final HousingActor actor;
  private final BuildingWriteRepository buildings;
  private final RoomTypeWriteRepository types;
  private final RoomWriteRepository rooms;
  private final BuildingReadRepository buildingReads;
  private final RoomReadRepository roomReads;
  private final RoomReservationProbe reservations;
  private final AuditRecorder audit;
  private final BusinessCalendar calendar;
  private final TransactionTemplate transaction;
  private final Clock clock;

  public ManageRoomHandler(
      HousingActor actor,
      BuildingWriteRepository buildings,
      RoomTypeWriteRepository types,
      RoomWriteRepository rooms,
      BuildingReadRepository buildingReads,
      RoomReadRepository roomReads,
      RoomReservationProbe reservations,
      AuditRecorder audit,
      BusinessCalendar calendar,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.actor = actor;
    this.buildings = buildings;
    this.types = types;
    this.rooms = rooms;
    this.buildingReads = buildingReads;
    this.roomReads = roomReads;
    this.reservations = reservations;
    this.audit = audit;
    this.calendar = calendar;
    this.transaction = new TransactionTemplate(transactions);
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
  public RoomResult create(UUID buildingId, String floor, String roomNumber, UUID roomTypeId) {
    UUID by = actor.require(Operation.ROOM_CREATE);
    return transaction.execute(status -> {
      Building building =
          buildings.findForShare(buildingId).orElseThrow(() -> missing("buildingId"));
      RoomType type = types.findForShare(roomTypeId).orElseThrow(() -> missing("roomTypeId"));
      Room room = Room.create(UUID.randomUUID(), building, floor, roomNumber, type);
      if (rooms.numberTaken(buildingId, room.roomNumber(), room.id())) {
        throw HousingError.ROOM_NUMBER_TAKEN.exception();
      }
      CapacityVersion latest =
          types
              .latestCapacityVersion(roomTypeId)
              .orElseThrow(() ->
                  DomainException.conflict(
                      "ROOM_TYPE_INVALID", "The room type has no capacity version."));
      LocalDate today = calendar.today();
      Instant now = clock.instant();
      long version = rooms.create(room, by, now);
      rooms.persist(
          new TypeAssociation(UUID.randomUUID(), room.id(), roomTypeId, latest.id(), today),
          by,
          now);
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
      return view(room, version, today);
    });
  }

  // TRACE: US-S1-F04-007 AC-S1-F04-007-01 BR-RM-03 BR-RM-38
  // TRACE: US-S1-F04-007 AC-S1-F04-007-02 BR-RM-35
  // TRACE: US-S1-F04-007 AC-S1-F04-007-03 BR-RM-39 BR-RM-42
  // TRACE: US-S1-F04-007 AC-S1-F04-007-04
  // TRACE: US-S1-F04-007 AC-S1-F04-007-05
  public Outcome<RoomResult> update(UUID id, Long version, String roomNumber) {
    UUID by = actor.require(Operation.ROOM_UPDATE_METADATA);
    return transaction.execute(status -> {
      Versioned<Room> stored =
          rooms.findForUpdate(id).orElseThrow(HousingError.NOT_FOUND::exception);
      HousingVersions.requireVersion(stored.version(), version);
      Room room = stored.value();
      // An omitted number leaves the room unchanged (contract §Edits).
      Changes changes = roomNumber == null ? new Changes() : room.renumber(roomNumber);
      LocalDate today = calendar.today();
      if (changes.isEmpty()) {
        return Outcome.unchanged(view(room, stored.version(), today));
      }
      if (rooms.numberTaken(room.buildingId(), room.roomNumber(), id)) {
        throw HousingError.ROOM_NUMBER_TAKEN.exception();
      }
      long updatedVersion = rooms.update(room, by, clock.instant());
      audit.record(
          AuditEntry.byUser(
              by, "ROOM_UPDATED", TARGET, id.toString(), changes.oldValues(), changes.newValues()));
      return Outcome.changed(view(room, updatedVersion, today));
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
  public Outcome<RoomResult> changeStatus(UUID id, RoomStatus target) {
    UUID by = actor.require(Operation.ROOM_CHANGE_STATUS);
    return transaction.execute(status -> {
      UUID buildingId = rooms.buildingOf(id).orElseThrow(HousingError.NOT_FOUND::exception);
      Building building =
          buildings.findForShare(buildingId).orElseThrow(HousingError.NOT_FOUND::exception);
      Versioned<Room> stored =
          rooms.findForUpdate(id).orElseThrow(HousingError.NOT_FOUND::exception);
      LocalDate today = calendar.today();
      Room room = stored.value();
      Changes changes =
          room.changeStatus(
              target,
              building.status() == RecordStatus.ACTIVE,
              () -> reservations.hasBlockingReservation(id, today));
      if (changes.isEmpty()) {
        return Outcome.unchanged(view(room, stored.version(), today));
      }
      long updatedVersion = rooms.update(room, by, clock.instant());
      audit.record(
          AuditEntry.byUser(
              by,
              "ROOM_STATUS_CHANGED",
              TARGET,
              id.toString(),
              changes.oldValues(),
              changes.newValues()));
      return Outcome.changed(view(room, updatedVersion, today));
    });
  }

  private static DomainException missing(String field) {
    return HousingError.REFERENCE_NOT_FOUND.exception(
        field, HousingError.REFERENCE_NOT_FOUND.message());
  }

  private RoomResult view(Room room, long version, LocalDate today) {
    RoomTypeAtRow type = roomReads.roomTypeAt(room.id(), today).orElse(null);
    return new RoomResult(
        room.id(),
        room.buildingId(),
        buildingReads.buildingCode(room.buildingId()).orElse(null),
        room.floor().text(),
        room.roomNumber(),
        room.status(),
        type == null ? null : type.roomTypeId(),
        type == null ? null : type.roomTypeName(),
        type == null ? null : type.capacityVersion(),
        type == null ? null : type.bedCapacity(),
        type == null ? null : type.monthlyRent(),
        version);
  }
}
