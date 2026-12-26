package vn.edu.hust.dmhust.modules.accommodation.application.auditscope;

import java.util.Collection;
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
 * <p>An entry or record names a cancellation request or a room assignment; either leads to one room
 * through {@code room_assignment}, and the room to its building through housing's room directory
 * (contract C-17). Anything else, an unknown id or a malformed reference is out of scope, so the
 * answer reveals nothing about it. Plain snapshot reads; no lock is taken.
 */
@Service
@Transactional(readOnly = true)
public class ReadAuditScopeHandler {

  /** The record type of 2.05 notices (the outcome feed's link target). */
  public static final String NOTICE_ASSIGNMENT = "ASSIGNMENT";

  private final AuditQuery audit;
  private final RoomAssignmentReadRepository assignments;
  private final CancellationRequestReadRepository requests;
  private final RoomDirectoryQuery rooms;
  private final AccommodationScope scopes;

  public ReadAuditScopeHandler(
      AuditQuery audit,
      RoomAssignmentReadRepository assignments,
      CancellationRequestReadRepository requests,
      RoomDirectoryQuery rooms,
      AccommodationScope scopes) {
    this.audit = audit;
    this.assignments = assignments;
    this.requests = requests;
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
    Map<Record, UUID> roomOf = roomsOf(records.values());
    Set<UUID> inScopeRooms = roomsInScope(staffAccountId, roomOf.values());
    Set<UUID> allowed = new HashSet<>();
    records.forEach((entry, record) -> {
      UUID room = roomOf.get(record);
      if (room != null && inScopeRooms.contains(room)) {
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
    UUID room = roomsOf(Set.of(record.get())).get(record.get());
    return room != null && roomsInScope(staffAccountId, Set.of(room)).contains(room);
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

  /** The room of each record that exists; a record of no room is absent. */
  private Map<Record, UUID> roomsOf(Collection<Record> records) {
    Set<UUID> assignmentIds = new HashSet<>();
    Set<UUID> requestIds = new HashSet<>();
    for (Record record : records) {
      (record.kind() == Kind.ASSIGNMENT ? assignmentIds : requestIds).add(record.id());
    }
    Map<Record, UUID> rooms = new HashMap<>();
    assignments
        .roomsOf(assignmentIds)
        .forEach((id, room) -> rooms.put(new Record(Kind.ASSIGNMENT, id), room));
    requests
        .roomsOf(requestIds)
        .forEach((id, room) -> rooms.put(new Record(Kind.REQUEST, id), room));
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
    REQUEST
  }

  private record Record(Kind kind, UUID id) {}
}
