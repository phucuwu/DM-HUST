package vn.edu.hust.dmhust.modules.housing.application.roomtype;

import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.housing.application.HousingActor;
import vn.edu.hust.dmhust.modules.housing.application.HousingObligations;
import vn.edu.hust.dmhust.modules.housing.application.HousingVersions;
import vn.edu.hust.dmhust.modules.housing.application.Outcome;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeFiguresRow;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeReadRepository;
import vn.edu.hust.dmhust.modules.housing.contract.GeneratedObligationProbe.ChangeKind;
import vn.edu.hust.dmhust.modules.housing.contract.GeneratedObligationProbe.HousingChange;
import vn.edu.hust.dmhust.modules.housing.domain.CapacityVersion;
import vn.edu.hust.dmhust.modules.housing.domain.Changes;
import vn.edu.hust.dmhust.modules.housing.domain.HousingError;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;
import vn.edu.hust.dmhust.modules.housing.domain.RoomType;
import vn.edu.hust.dmhust.modules.housing.domain.Versioned;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.RoomTypeWriteRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.audit.AuditedOperations;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ErrorKind;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * Room-type operations (US-S1-F04-002 to 005; Room v0.4 PR-RT-02 to 05; ERD v1 §11.1). Only a
 * Housing Manager may call them. Capacity and rent are never edited in place: capacity changes add
 * a version, and rent scheduling (PR-RT-01) is Sprint 2.
 */
@Service
public class ManageRoomTypeHandler {

  static final String TARGET = "ROOM_TYPE";

  private final HousingActor actor;
  private final RoomTypeWriteRepository types;
  private final RoomTypeReadRepository queries;
  private final AuditRecorder audit;
  private final AuditedOperations audited;
  private final HousingObligations obligations;
  private final BusinessCalendar calendar;
  private final TransactionTemplate transaction;
  private final Clock clock;

  public ManageRoomTypeHandler(
      HousingActor actor,
      RoomTypeWriteRepository types,
      RoomTypeReadRepository queries,
      AuditRecorder audit,
      AuditedOperations audited,
      HousingObligations obligations,
      BusinessCalendar calendar,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.actor = actor;
    this.types = types;
    this.queries = queries;
    this.audit = audit;
    this.audited = audited;
    this.obligations = obligations;
    this.calendar = calendar;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  /** No lock: name uniqueness is the index's job, with a pre-check for the message (§11.1). */
  // TRACE: US-S1-F04-002 AC-S1-F04-002-01 BR-RT-02 BR-RT-05 BR-RT-07 BR-RT-10 BR-RT-11 BR-RT-19
  // TRACE: US-S1-F04-002 AC-S1-F04-002-01 BR-RT-21 BR-RT-26
  // TRACE: US-S1-F04-002 AC-S1-F04-002-02 BR-RT-25
  // TRACE: US-S1-F04-002 AC-S1-F04-002-03 BR-RT-02 BR-RT-11 BR-RT-26
  // TRACE: US-S1-F04-002 AC-S1-F04-002-04
  // TRACE: US-S1-F04-002 AC-S1-F04-002-05
  public RoomTypeResult create(
      String name, String description, Integer bedCapacity, Long monthlyRent) {
    UUID by = actor.require(Operation.ROOM_TYPE_CREATE);
    return transaction.execute(status -> {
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
      if (types.nameTaken(type.name(), type.id())) {
        throw HousingError.ROOM_TYPE_NAME_TAKEN.exception();
      }
      var now = clock.instant();
      long version = types.create(type, by, now);
      types.persist(created.capacity(), by, now);
      types.persist(created.rent(), by, now);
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
      return view(type, version, today);
    });
  }

  // TRACE: US-S1-F04-003 AC-S1-F04-003-01 BR-RT-10 BR-RT-25 BR-RT-28 BR-RT-31
  // TRACE: US-S1-F04-003 AC-S1-F04-003-02 BR-RT-28
  // TRACE: US-S1-F04-003 AC-S1-F04-003-03
  // TRACE: US-S1-F04-003 AC-S1-F04-003-04
  public Outcome<RoomTypeResult> edit(
      UUID id, Long version, String name, boolean descriptionGiven, String description) {
    UUID by = actor.require(Operation.ROOM_TYPE_EDIT);
    return transaction.execute(status -> {
      Versioned<RoomType> stored = locked(id);
      HousingVersions.requireVersion(stored.version(), version);
      RoomType type = stored.value();
      Changes changes = type.edit(name, descriptionGiven, description);
      LocalDate today = calendar.today();
      if (changes.isEmpty()) {
        return Outcome.unchanged(view(type, stored.version(), today));
      }
      if (changes.contains("name") && types.nameTaken(type.name(), id)) {
        throw HousingError.ROOM_TYPE_NAME_TAKEN.exception();
      }
      long updatedVersion = types.update(type, by, clock.instant());
      audit.record(
          AuditEntry.byUser(
              by,
              "ROOM_TYPE_UPDATED",
              TARGET,
              id.toString(),
              changes.oldValues(),
              changes.newValues()));
      return Outcome.changed(view(type, updatedVersion, today));
    });
  }

  /**
   * Adds the next capacity version to a type no room uses now or later. The type row is locked
   * {@code FOR UPDATE}, and room creation holds it {@code FOR SHARE} while it reads the latest
   * version, so no room is ever created on a superseded version (AC-S1-F04-004-04).
   *
   * <p>Under that lock, Finance is asked whether a billed month from today on is attributed to the
   * type (record 29 G-1, G-3): the new version applies from today's business midnight, open-ended,
   * and an issued or NO_CHARGE month refuses it with 409 {@code GENERATED_OBLIGATIONS_EXIST}.
   */
  // TRACE: US-S1-F04-004 AC-S1-F04-004-01 BR-RT-18 BR-RT-19 BR-RT-29 BR-RT-30
  // TRACE: US-S1-F04-004 AC-S1-F04-004-02 BR-RT-18
  // TRACE: US-S1-F04-004 AC-S1-F04-004-03 BR-RT-18
  // TRACE: US-S1-F04-004 AC-S1-F04-004-04 BR-RT-18 BR-RT-19
  // TRACE: US-S1-F04-004 AC-S1-F04-004-05
  // TRACE: US-S2-F15-004 AC-S2-F15-004-05 BR-RT-15 BR-RT-16 BR-RM-55
  public Outcome<RoomTypeResult> reviseCapacity(UUID id, Integer bedCapacity) {
    UUID by = actor.require(Operation.ROOM_TYPE_REVISE_CAPACITY);
    return transaction.execute(status -> {
      Versioned<RoomType> stored = locked(id);
      RoomType type = stored.value();
      LocalDate today = calendar.today();
      CapacityVersion latest =
          types
              .latestCapacityVersion(id)
              .orElseThrow(() ->
                  DomainException.conflict(
                      "ROOM_TYPE_INVALID", "The room type has no capacity version."));
      Optional<CapacityVersion> next =
          type.reviseCapacity(
              latest, bedCapacity, types.isReferenced(id, today), UUID.randomUUID());
      if (next.isEmpty()) {
        return Outcome.unchanged(view(type, stored.version(), today));
      }
      obligations.requireNoneGenerated(
          new HousingChange(
              Set.of(),
              Set.of(id),
              today.atStartOfDay(calendar.zone()).toInstant(),
              Optional.empty(),
              ChangeKind.CAPACITY));
      types.persist(next.get(), by, clock.instant());
      audit.record(
          AuditEntry.byUser(
              by,
              "ROOM_TYPE_CAPACITY_REVISED",
              TARGET,
              id.toString(),
              Map.of(
                  "capacityVersion", latest.versionNumber(),
                  "bedCapacity", latest.bedCapacity()),
              Map.of(
                  "capacityVersion",
                  next.get().versionNumber(),
                  "bedCapacity",
                  next.get().bedCapacity())));
      return Outcome.changed(view(type, stored.version(), today));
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
  public Outcome<RoomTypeResult> deactivate(UUID id) {
    UUID by = actor.require(Operation.ROOM_TYPE_CHANGE_ACTIVATION);
    return audited.run(
        () -> {
          Versioned<RoomType> stored = locked(id);
          RoomType type = stored.value();
          String before = type.status().name();
          LocalDate today = calendar.today();
          if (!type.deactivate(types.hasPendingIncoming(id, today))) {
            return Outcome.unchanged(view(type, stored.version(), today));
          }
          return Outcome.changed(statusChanged(type, before, by, "ROOM_TYPE_DEACTIVATED", today));
        },
        failure ->
            failure instanceof DomainException rule
                    && rule.kind() == ErrorKind.CONFLICT
                    && HousingError.ROOM_TYPE_HAS_PENDING_REASSIGNMENT.name().equals(rule.code())
                ? Optional.of(
                    new AuditedOperations.Rejection(
                        AuditEntry.byUser(
                            by,
                            "ROOM_TYPE_DEACTIVATED",
                            TARGET,
                            id.toString(),
                            Map.of("status", RecordStatus.ACTIVE.name()),
                            Map.of("status", RecordStatus.INACTIVE.name())),
                        rule.code()))
                : Optional.empty());
  }

  // TRACE: US-S1-F04-005 AC-S1-F04-005-03 BR-RT-21
  // TRACE: US-S1-F04-005 AC-S1-F04-005-06 BR-RT-21
  public Outcome<RoomTypeResult> reactivate(UUID id) {
    UUID by = actor.require(Operation.ROOM_TYPE_CHANGE_ACTIVATION);
    return transaction.execute(status -> {
      Versioned<RoomType> stored = locked(id);
      RoomType type = stored.value();
      String before = type.status().name();
      LocalDate today = calendar.today();
      if (!type.reactivate()) {
        return Outcome.unchanged(view(type, stored.version(), today));
      }
      return Outcome.changed(statusChanged(type, before, by, "ROOM_TYPE_REACTIVATED", today));
    });
  }

  private RoomTypeResult statusChanged(
      RoomType type, String before, UUID by, String eventType, LocalDate today) {
    long updatedVersion = types.update(type, by, clock.instant());
    audit.record(
        AuditEntry.byUser(
            by,
            eventType,
            TARGET,
            type.id().toString(),
            Map.of("status", before),
            Map.of("status", type.status().name())));
    return view(type, updatedVersion, today);
  }

  private Versioned<RoomType> locked(UUID id) {
    return types.findForUpdate(id).orElseThrow(HousingError.NOT_FOUND::exception);
  }

  private RoomTypeResult view(RoomType type, long version, LocalDate today) {
    RoomTypeFiguresRow figures =
        queries.typeFigures(type.id(), today).orElse(new RoomTypeFiguresRow(0, 0, null, null));
    return new RoomTypeResult(
        type.id(),
        type.name(),
        type.description(),
        type.status(),
        figures.capacityVersion(),
        figures.bedCapacity(),
        figures.monthlyRent(),
        figures.rentEffectiveFrom(),
        version);
  }
}
