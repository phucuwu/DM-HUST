package vn.edu.hust.dmhust.modules.accommodation.application.auditscope;

import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.accommodation.application.AccommodationAudit;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.CancellationRequestReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ClearanceReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ResidencyEventReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.RoomAssignmentReadRepository;
import vn.edu.hust.dmhust.modules.housing.contract.AccommodationScope;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery;
import vn.edu.hust.dmhust.platform.audit.AuditQuery;
import vn.edu.hust.dmhust.platform.audit.AuditQuery.AuditTarget;

/**
 * Whether a 2.05 audit entry or record is in an Accommodation Staff member's scope (S2-F14 contract
 * C-15, AC-S2-F14-009-06; S2-F17 contract N-05), implemented by A under record 22 D-2. The rule is
 * proposal P-11: in scope when a room the entry affects is in a building among the member's current
 * buildings (housing contract C-03, read once per call, without a lock).
 *
 * <p>An entry or record names a cancellation request or a room assignment, which leads to one room
 * through {@code room_assignment}, or the residency event of a move, which leads to both rooms (at
 * least one in scope is enough), or a clearance, which leads to the room its departure ended. The
 * room leads to its building through housing's room directory (contract C-17). Anything else, an
 * unknown id or a malformed reference is out of scope, so the answer reveals nothing about it.
 * Plain snapshot reads; no lock is taken.
 */
@Service
@Transactional(readOnly = true)
public class ReadAuditScopeHandler {

  /** The record type of 2.05 notices (the outcome feed's link target). */
  public static final String NOTICE_ASSIGNMENT = "ASSIGNMENT";

  private final AuditQuery audit;
  private final RoomAssignmentReadRepository assignments;
  private final CancellationRequestReadRepository requests;
  private final ResidencyEventReadRepository events;
  private final ClearanceReadRepository clearances;
  private final RoomDirectoryQuery rooms;
  private final AccommodationScope scopes;

  public ReadAuditScopeHandler(
      AuditQuery audit,
      RoomAssignmentReadRepository assignments,
      CancellationRequestReadRepository requests,
      ResidencyEventReadRepository events,
      ClearanceReadRepository clearances,
      RoomDirectoryQuery rooms,
      AccommodationScope scopes) {
    this.audit = audit;
    this.assignments = assignments;
    this.requests = requests;
    this.events = events;
    this.clearances = clearances;
    this.rooms = rooms;
    this.scopes = scopes;
  }

  /** The RESIDENCY entries among {@code auditEventIds} whose room is in the staff's buildings. */
  // TRACE: US-S2-F17-008 AC-S2-F17-008-04
  public Set<UUID> inScope(UUID staffAccountId, Collection<UUID> auditEventIds) {
    Objects.requireNonNull(staffAccountId, "staffAccountId");
    if (auditEventIds.isEmpty()) {
      return Set.of();
    }
    Map<UUID, AuditTarget> targets =
        audit.targetsOf(AccommodationAudit.DOMAIN, Set.copyOf(auditEventIds));
    Map<UUID, Record> records = new HashMap<>();
    targets.forEach((entry, target) ->
        record(target.targetType(), target.targetId())
            .ifPresent(record -> records.put(entry, record)));
    if (records.isEmpty()) {
      return Set.of();
    }
    Map<Record, Set<UUID>> roomsOf = roomsOf(records.values());
    Set<UUID> inScopeRooms = roomsInScope(staffAccountId, all(roomsOf.values()));
    Set<UUID> allowed = new HashSet<>();
    records.forEach((entry, record) -> {
      if (roomsOf.getOrDefault(record, Set.of()).stream().anyMatch(inScopeRooms::contains)) {
        allowed.add(entry);
      }
    });
    return Set.copyOf(allowed);
  }

  /** The same answer for a notice's record, for the failure queue (proposal P-06). */
  // TRACE: US-S2-F17-005 AC-S2-F17-005-03
  public boolean recordInScope(UUID staffAccountId, String recordType, String recordRef) {
    Objects.requireNonNull(staffAccountId, "staffAccountId");
    Optional<Record> record = record(recordType, recordRef);
    if (record.isEmpty()) {
      return false;
    }
    Set<UUID> affected = roomsOf(Set.of(record.get())).getOrDefault(record.get(), Set.of());
    return !roomsInScope(staffAccountId, affected).isEmpty();
  }

  /**
   * The rooms among {@code roomIds} whose building is in the staff's current scope. Named by room,
   * so a caller compares rooms; the buildings themselves are never returned.
   */
  private Set<UUID> roomsInScope(UUID staffAccountId, Collection<UUID> roomIds) {
    if (roomIds.isEmpty()) {
      return Set.of();
    }
    AccommodationScope.Scope scope = scopes.of(staffAccountId);
    if (scope.buildings().isEmpty()) {
      return Set.of();
    }
    Set<UUID> inScope = new HashSet<>();
    rooms
        .labels(Set.copyOf(roomIds))
        .forEach((room, label) -> {
          if (scope.includes(label.buildingId())) {
            inScope.add(room);
          }
        });
    return inScope;
  }

  private static Set<UUID> all(Collection<Set<UUID>> rooms) {
    Set<UUID> all = new HashSet<>();
    rooms.forEach(all::addAll);
    return all;
  }

  /** The rooms of each record that exists: one, or both of a move. A record of none is absent. */
  private Map<Record, Set<UUID>> roomsOf(Collection<Record> records) {
    Map<Kind, Set<UUID>> ids = new EnumMap<>(Kind.class);
    for (Kind kind : Kind.values()) {
      ids.put(kind, new HashSet<>());
    }
    records.forEach(record -> ids.get(record.kind()).add(record.id()));
    Map<Record, Set<UUID>> rooms = new HashMap<>();
    assignments
        .roomsOf(ids.get(Kind.ASSIGNMENT))
        .forEach((id, room) -> rooms.put(new Record(Kind.ASSIGNMENT, id), Set.of(room)));
    requests
        .roomsOf(ids.get(Kind.REQUEST))
        .forEach((id, room) -> rooms.put(new Record(Kind.REQUEST, id), Set.of(room)));
    events
        .roomsOf(ids.get(Kind.EVENT))
        .forEach((id, sides) -> rooms.put(new Record(Kind.EVENT, id), sides));
    clearances
        .roomsOf(ids.get(Kind.CLEARANCE))
        .forEach((id, room) -> rooms.put(new Record(Kind.CLEARANCE, id), Set.of(room)));
    return rooms;
  }

  /** The 2.05 record a type and reference name; empty for any other type or a non-UUID ref. */
  private static Optional<Record> record(String type, String ref) {
    if (type == null || ref == null) {
      return Optional.empty();
    }
    Kind kind =
        switch (type) {
          case NOTICE_ASSIGNMENT, AccommodationAudit.TARGET_ASSIGNMENT -> Kind.ASSIGNMENT;
          case AccommodationAudit.TARGET_REQUEST -> Kind.REQUEST;
          case AccommodationAudit.TARGET_EVENT -> Kind.EVENT;
          case AccommodationAudit.TARGET_CLEARANCE -> Kind.CLEARANCE;
          default -> null;
        };
    if (kind == null) {
      return Optional.empty();
    }
    try {
      return Optional.of(new Record(kind, UUID.fromString(ref)));
    } catch (IllegalArgumentException malformed) {
      return Optional.empty();
    }
  }

  private enum Kind {
    ASSIGNMENT,
    REQUEST,
    EVENT,
    CLEARANCE
  }

  private record Record(Kind kind, UUID id) {}
}
