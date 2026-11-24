package vn.edu.hust.dmhust.modules.housing.application.roomtype.command;

import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.housing.application.HousingActor;
import vn.edu.hust.dmhust.modules.housing.application.HousingVersions;
import vn.edu.hust.dmhust.modules.housing.application.HousingViews.RoomTypeView;
import vn.edu.hust.dmhust.modules.housing.application.Outcome;
import vn.edu.hust.dmhust.modules.housing.domain.CapacityVersion;
import vn.edu.hust.dmhust.modules.housing.domain.Changes;
import vn.edu.hust.dmhust.modules.housing.domain.HousingError;
import vn.edu.hust.dmhust.modules.housing.domain.HousingRuleException;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;
import vn.edu.hust.dmhust.modules.housing.domain.RoomType;
import vn.edu.hust.dmhust.modules.housing.domain.entity.CapacityVersionEntity;
import vn.edu.hust.dmhust.modules.housing.domain.entity.RentPriceEntity;
import vn.edu.hust.dmhust.modules.housing.domain.entity.RoomTypeEntity;
import vn.edu.hust.dmhust.modules.housing.domain.repository.read.HousingReadRepository;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.HousingWrite;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.RoomTypeWriteRepository;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.audit.AuditedOperations;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * Room-type operations (US-S1-F04-002 to 005; Room v0.4 PR-RT-02 to 05; ERD v1 §11.1). Only a
 * Housing Manager may call them. Capacity and rent are never edited in place: capacity changes add
 * a version, and rent scheduling (PR-RT-01) is Sprint 2.
 */
@Service
public class ManageRoomTypesHandler {

  static final String TARGET = "ROOM_TYPE";

  private final HousingActor actor;
  private final RoomTypeWriteRepository types;
  private final HousingReadRepository queries;
  private final HousingWrite write;
  private final AuditRecorder audit;
  private final AuditedOperations audited;
  private final BusinessCalendar calendar;
  private final Clock clock;

  public ManageRoomTypesHandler(
      HousingActor actor,
      RoomTypeWriteRepository types,
      HousingReadRepository queries,
      HousingWrite write,
      AuditRecorder audit,
      AuditedOperations audited,
      BusinessCalendar calendar,
      Clock clock) {
    this.actor = actor;
    this.types = types;
    this.queries = queries;
    this.write = write;
    this.audit = audit;
    this.audited = audited;
    this.calendar = calendar;
    this.clock = clock;
  }

  /** No lock: name uniqueness is the index's job, with a pre-check for the message (§11.1). */
  // TRACE: US-S1-F04-002 AC-S1-F04-002-01 BR-RT-02 BR-RT-05 BR-RT-07 BR-RT-10 BR-RT-11 BR-RT-19
  // TRACE: US-S1-F04-002 AC-S1-F04-002-01 BR-RT-21 BR-RT-26
  // TRACE: US-S1-F04-002 AC-S1-F04-002-02 BR-RT-25
  // TRACE: US-S1-F04-002 AC-S1-F04-002-03 BR-RT-02 BR-RT-11 BR-RT-26
  // TRACE: US-S1-F04-002 AC-S1-F04-002-04
  // TRACE: US-S1-F04-002 AC-S1-F04-002-05
  public RoomTypeView create(
      String name, String description, Integer bedCapacity, Long monthlyRent) {
    UUID by = actor.requireHousingManager();
    return write.run(() -> {
      LocalDate today = calendar.today();
      RoomType.Created created =
          RoomType.create(
              UUID.randomUUID(),
              name,
              description,
              bedCapacity,
              monthlyRent,
              UUID.randomUUID(),
              UUID.randomUUID(),
              today);
      RoomType type = created.type();
      if (queries.roomTypeNameTaken(type.name(), type.id())) {
        throw new HousingRuleException(HousingError.ROOM_TYPE_NAME_TAKEN);
      }
      var now = clock.instant();
      RoomTypeEntity entity = RoomTypeEntity.created(type, by, now);
      write.persist(entity);
      write.persist(new CapacityVersionEntity(created.capacity(), by, now));
      write.persist(new RentPriceEntity(created.rent(), by, now));
      write.flush();
      Map<String, Object> values = new LinkedHashMap<>();
      values.put("name", type.name());
      values.put("description", type.description());
      values.put("status", type.status().name());
      values.put("capacityVersion", created.capacity().versionNumber());
      values.put("bedCapacity", created.capacity().bedCapacity());
      values.put("monthlyRent", created.rent().monthlyRent());
      values.put("rentEffectiveFrom", created.rent().effectiveFrom().toString());
      audit.record(
          AuditEntry.byUser(by, "ROOM_TYPE_CREATED", TARGET, type.id().toString(), null, values));
      return view(entity, today);
    });
  }

  // TRACE: US-S1-F04-003 AC-S1-F04-003-01 BR-RT-10 BR-RT-25 BR-RT-28 BR-RT-31
  // TRACE: US-S1-F04-003 AC-S1-F04-003-02 BR-RT-28
  // TRACE: US-S1-F04-003 AC-S1-F04-003-03
  // TRACE: US-S1-F04-003 AC-S1-F04-003-04
  public Outcome<RoomTypeView> edit(
      UUID id, Long version, String name, boolean descriptionGiven, String description) {
    UUID by = actor.requireHousingManager();
    return write.run(() -> {
      RoomTypeEntity entity = locked(id);
      HousingVersions.requireVersion(entity.getVersion(), version);
      RoomType type = entity.toDomain();
      Changes changes = type.edit(name, descriptionGiven, description);
      LocalDate today = calendar.today();
      if (changes.isEmpty()) {
        return Outcome.unchanged(view(entity, today));
      }
      if (changes.contains("name") && queries.roomTypeNameTaken(type.name(), id)) {
        throw new HousingRuleException(HousingError.ROOM_TYPE_NAME_TAKEN);
      }
      entity.apply(type, by, clock.instant());
      write.flush();
      audit.record(
          AuditEntry.byUser(
              by,
              "ROOM_TYPE_UPDATED",
              TARGET,
              id.toString(),
              changes.oldValues(),
              changes.newValues()));
      return Outcome.changed(view(entity, today));
    });
  }

  /**
   * Adds the next capacity version to a type no room uses now or later. The type row is locked
   * {@code FOR UPDATE}, and room creation holds it {@code FOR SHARE} while it reads the latest
   * version, so no room is ever created on a superseded version (AC-S1-F04-004-04).
   */
  // TRACE: US-S1-F04-004 AC-S1-F04-004-01 BR-RT-18 BR-RT-19 BR-RT-29 BR-RT-30
  // TRACE: US-S1-F04-004 AC-S1-F04-004-02 BR-RT-18
  // TRACE: US-S1-F04-004 AC-S1-F04-004-03 BR-RT-18
  // TRACE: US-S1-F04-004 AC-S1-F04-004-04 BR-RT-18 BR-RT-19
  // TRACE: US-S1-F04-004 AC-S1-F04-004-05
  public Outcome<RoomTypeView> reviseCapacity(UUID id, Integer bedCapacity) {
    UUID by = actor.requireHousingManager();
    return write.run(() -> {
      RoomTypeEntity entity = locked(id);
      LocalDate today = calendar.today();
      CapacityVersion latest =
          types.latestCapacityVersion(id).orElseThrow(IllegalStateException::new).toDomain();
      Optional<CapacityVersion> next =
          entity
              .toDomain()
              .reviseCapacity(
                  latest, bedCapacity, queries.typeReferenced(id, today), UUID.randomUUID());
      if (next.isEmpty()) {
        return Outcome.unchanged(view(entity, today));
      }
      write.persist(new CapacityVersionEntity(next.get(), by, clock.instant()));
      write.flush();
      audit.record(
          AuditEntry.byUser(
              by,
              "ROOM_TYPE_CAPACITY_REVISED",
              TARGET,
              id.toString(),
              Map.of(
                  "capacityVersion", latest.versionNumber(), "bedCapacity", latest.bedCapacity()),
              Map.of(
                  "capacityVersion",
                  next.get().versionNumber(),
                  "bedCapacity",
                  next.get().bedCapacity())));
      return Outcome.changed(view(entity, today));
    });
  }

  /**
   * Deactivation runs through {@link AuditedOperations}: a refusal for a pending incoming
   * association leaves a REJECTED audit row, written after the rollback (BR-RT-10, BR-RT-23). For
   * that reason this method must never run inside a transaction (analysis L4).
   */
  // TRACE: US-S1-F04-005 AC-S1-F04-005-01 BR-RT-21 BR-RT-22 BR-RT-34
  // TRACE: US-S1-F04-005 AC-S1-F04-005-02 BR-RT-23 BR-RT-10
  // TRACE: US-S1-F04-005 AC-S1-F04-005-04 BR-RT-21
  // TRACE: US-S1-F04-005 AC-S1-F04-005-06 BR-RT-21
  public Outcome<RoomTypeView> deactivate(UUID id) {
    UUID by = actor.requireHousingManager();
    return audited.run(
        () ->
            write.run(() -> {
              RoomTypeEntity entity = locked(id);
              RoomType type = entity.toDomain();
              LocalDate today = calendar.today();
              if (!type.deactivate(queries.pendingIncoming(id, today))) {
                return Outcome.unchanged(view(entity, today));
              }
              return Outcome.changed(
                  statusChanged(entity, type, by, "ROOM_TYPE_DEACTIVATED", today));
            }),
        failure ->
            failure instanceof HousingRuleException rule
                    && rule.error() == HousingError.ROOM_TYPE_HAS_PENDING_REASSIGNMENT
                ? Optional.of(
                    new AuditedOperations.Rejection(
                        AuditEntry.byUser(
                            by,
                            "ROOM_TYPE_DEACTIVATED",
                            TARGET,
                            id.toString(),
                            Map.of("status", RecordStatus.ACTIVE.name()),
                            Map.of("status", RecordStatus.INACTIVE.name())),
                        rule.error().name()))
                : Optional.empty());
  }

  // TRACE: US-S1-F04-005 AC-S1-F04-005-03 BR-RT-21
  // TRACE: US-S1-F04-005 AC-S1-F04-005-06 BR-RT-21
  public Outcome<RoomTypeView> reactivate(UUID id) {
    UUID by = actor.requireHousingManager();
    return write.run(() -> {
      RoomTypeEntity entity = locked(id);
      RoomType type = entity.toDomain();
      LocalDate today = calendar.today();
      if (!type.reactivate()) {
        return Outcome.unchanged(view(entity, today));
      }
      return Outcome.changed(statusChanged(entity, type, by, "ROOM_TYPE_REACTIVATED", today));
    });
  }

  private RoomTypeView statusChanged(
      RoomTypeEntity entity, RoomType type, UUID by, String eventType, LocalDate today) {
    String before = entity.getStatus().name();
    entity.apply(type, by, clock.instant());
    write.flush();
    audit.record(
        AuditEntry.byUser(
            by,
            eventType,
            TARGET,
            entity.getId().toString(),
            Map.of("status", before),
            Map.of("status", type.status().name())));
    return view(entity, today);
  }

  private RoomTypeEntity locked(UUID id) {
    return types
        .findForUpdate(id)
        .orElseThrow(() -> new HousingRuleException(HousingError.NOT_FOUND));
  }

  private RoomTypeView view(RoomTypeEntity entity, LocalDate today) {
    HousingReadRepository.TypeFigures figures = queries.typeFigures(entity.getId(), today);
    return new RoomTypeView(
        entity.getId(),
        entity.getName(),
        entity.getDescription(),
        entity.getStatus(),
        figures.capacityVersion(),
        figures.bedCapacity(),
        figures.monthlyRent(),
        figures.rentEffectiveFrom(),
        entity.getVersion());
  }
}
