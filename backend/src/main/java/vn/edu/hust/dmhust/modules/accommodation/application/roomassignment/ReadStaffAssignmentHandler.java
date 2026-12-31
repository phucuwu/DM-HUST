package vn.edu.hust.dmhust.modules.accommodation.application.roomassignment;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.AccommodationActor;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.StaffScope;
import vn.edu.hust.dmhust.modules.accommodation.application.cancellationrequest.StaffRequestViews;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ResidencyEventReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffAssignmentReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffAssignmentRow;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffRequestReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.residency.PresenceRules;
import vn.edu.hust.dmhust.modules.accommodation.application.residency.PresenceRules.ReservationCheck;
import vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentStatus;
import vn.edu.hust.dmhust.modules.accommodation.domain.ReservationInterval;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomAssignment;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery.RoomLabel;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility.Enrollment;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * The staff views of room assignments, each limited to the caller's current buildings: the list and
 * one assignment with its history (T-3, T-4 of http-api.md), and the work lists of no-shows,
 * overstay conflicts and enrollment changes (T-12 to T-14). The work lists are derived on read; no
 * flag is stored (data-model §5).
 */
@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ReadStaffAssignmentHandler {

  /** The most ids one eligibility read accepts. */
  private static final int BATCH = 1000;

  private final AccommodationActor actor;
  private final StaffScope scope;
  private final StaffAssignmentReadRepository assignments;
  private final ResidencyEventReadRepository events;
  private final StaffRequestReadRepository requests;
  private final StaffAssignmentViews views;
  private final StaffRequestViews requestViews;
  private final PresenceRules presence;
  private final RoomDirectoryQuery directory;
  private final StudentEligibility eligibility;
  private final Clock clock;

  public ReadStaffAssignmentHandler(
      AccommodationActor actor,
      StaffScope scope,
      StaffAssignmentReadRepository assignments,
      ResidencyEventReadRepository events,
      StaffRequestReadRepository requests,
      StaffAssignmentViews views,
      StaffRequestViews requestViews,
      PresenceRules presence,
      RoomDirectoryQuery directory,
      StudentEligibility eligibility,
      Clock clock) {
    this.actor = actor;
    this.scope = scope;
    this.assignments = assignments;
    this.events = events;
    this.requests = requests;
    this.views = views;
    this.requestViews = requestViews;
    this.presence = presence;
    this.directory = directory;
    this.eligibility = eligibility;
    this.clock = clock;
  }

  /**
   * One page of the assignments in scope; a null filter does not filter. A room or building outside
   * the scope answers an empty page, as an unknown one does.
   */
  // TRACE: US-S2-F14-009 AC-S2-F14-009-01 AC-S2-F14-009-02 BR-AUTH-04
  public Page<StaffAssignmentResult> list(
      UUID roomId, UUID buildingId, AssignmentStatus status, UUID studentId, Pageable page) {
    Set<UUID> rooms = scope.rooms(actor.require(Operation.ASSIGNMENT_READ), buildingId);
    if (roomId != null) {
      rooms = rooms.contains(roomId) ? Set.of(roomId) : Set.of();
    }
    return view(
        assignments.page(
            rooms, status, studentId, sorted(page, Sort.by(Sort.Order.desc("startDate")))));
  }

  /** The assignment, its history in the order recorded, and its requests, newest first. */
  // TRACE: US-S2-F14-009 AC-S2-F14-009-01 AC-S2-F14-009-02 BR-AUTH-04
  // TRACE: US-S2-F14-007 AC-S2-F14-007-01
  public AssignmentHistoryResult read(UUID assignmentId) {
    UUID staff = actor.require(Operation.ASSIGNMENT_READ);
    StaffAssignmentRow row = assignments.find(assignmentId).orElseThrow(DomainException::notFound);
    scope.room(staff, row.assignment().roomId());
    return new AssignmentHistoryResult(
        views.of(List.of(row)).getFirst(),
        events.historyOf(assignmentId),
        requestViews.of(requests.ofAssignment(assignmentId)));
  }

  /** ALLOCATED assignments whose reservation has ended without an arrival. */
  // TRACE: US-S2-F14-005 AC-S2-F14-005-01 BR-RM-40
  public Page<StaffAssignmentResult> noShows(Pageable page) {
    UUID staff = actor.require(Operation.NO_SHOW_LIST_READ);
    return view(
        assignments.noShows(
            scope.rooms(staff, null),
            now(),
            sorted(page, Sort.by(Sort.Order.asc("reservedUntil")))));
  }

  /** ALLOCATED assignments whose student is not STUDYING any more. */
  // TRACE: US-S2-F14-002 AC-S2-F14-002-06
  public Page<StaffAssignmentResult> enrollmentReview(Pageable page) {
    UUID staff = actor.require(Operation.ASSIGNMENT_READ);
    List<StaffAssignmentRow> allocated = assignments.allocated(scope.rooms(staff, null));
    List<UUID> students =
        allocated.stream().map(r -> r.assignment().studentAccountId()).distinct().toList();
    Map<UUID, StudentEligibility.Facts> facts = new HashMap<>();
    for (int from = 0; from < students.size(); from += BATCH) {
      facts.putAll(
          eligibility.readAll(students.subList(from, Math.min(students.size(), from + BATCH))));
    }
    List<StaffAssignmentRow> changed =
        allocated.stream()
            .filter(r -> !studying(facts.get(r.assignment().studentAccountId())))
            .toList();
    return new PageImpl<>(views.of(slice(changed, page)), page, changed.size());
  }

  /** The rooms where someone past their expected end is in the way of a later reservation. */
  // TRACE: US-S2-F14-007 AC-S2-F14-007-03
  public Page<OverstayConflictResult> overstayConflicts(Pageable page) {
    UUID staff = actor.require(Operation.ASSIGNMENT_READ);
    Instant now = now();
    Map<UUID, List<StaffAssignmentRow>> overstaying =
        byRoom(assignments.overstaying(scope.rooms(staff, null), now));
    Map<UUID, List<StaffAssignmentRow>> allocatedByRoom =
        byRoom(assignments.allocated(overstaying.keySet()));
    List<ReservationCheck> checks = new ArrayList<>();
    allocatedByRoom
        .values()
        .forEach(reservedList ->
            reservedList.forEach(row -> {
              RoomAssignment reserved = row.assignment();
              ReservationInterval reservation = reserved.reservation();
              Instant from = reservation.from().isBefore(now) ? now : reservation.from();
              boolean ended = reservation.until() != null && !reservation.until().isAfter(from);
              if (!ended) {
                checks.add(
                    new ReservationCheck(
                        reserved.id(),
                        reserved.roomId(),
                        reserved.studentAccountId(),
                        new ReservationInterval(from, reservation.until())));
              }
            }));
    Set<UUID> blockedIds = presence.blockedIds(checks, now);
    Map<UUID, List<StaffAssignmentRow>> conflicting = new HashMap<>();
    allocatedByRoom.forEach((room, reserved) -> {
      List<StaffAssignmentRow> blocked =
          reserved.stream().filter(r -> blockedIds.contains(r.assignment().id())).toList();
      if (!blocked.isEmpty()) {
        conflicting.put(room, blocked);
      }
    });
    List<RoomLabel> rooms =
        directory.labels(Set.copyOf(conflicting.keySet())).values().stream()
            .sorted(
                Comparator.comparing(RoomLabel::buildingCode)
                    .thenComparing(RoomLabel::roomNumber)
                    .thenComparing(RoomLabel::roomId))
            .toList();
    List<RoomLabel> pageRooms = slice(rooms, page);
    List<StaffAssignmentRow> pageRows = new ArrayList<>();
    for (RoomLabel room : pageRooms) {
      pageRows.addAll(overstaying.get(room.roomId()));
      pageRows.addAll(conflicting.get(room.roomId()));
    }
    Map<UUID, StaffAssignmentResult> viewed =
        views.of(pageRows).stream()
            .collect(Collectors.toMap(r -> r.assignment().id(), Function.identity()));
    List<OverstayConflictResult> items =
        pageRooms.stream()
            .map(room ->
                new OverstayConflictResult(
                    room,
                    overstaying.get(room.roomId()).stream()
                        .map(r -> viewed.get(r.assignment().id()))
                        .toList(),
                    conflicting.get(room.roomId()).stream()
                        .map(r -> viewed.get(r.assignment().id()))
                        .toList()))
            .toList();
    return new PageImpl<>(items, page, rooms.size());
  }

  private static boolean studying(StudentEligibility.Facts facts) {
    return facts != null && facts.enrollment().filter(e -> e == Enrollment.STUDYING).isPresent();
  }

  private static Map<UUID, List<StaffAssignmentRow>> byRoom(List<StaffAssignmentRow> rows) {
    return rows.stream().collect(Collectors.groupingBy(r -> r.assignment().roomId()));
  }

  private static <T> List<T> slice(List<T> all, Pageable page) {
    int from = (int) Math.min(all.size(), page.getOffset());
    return new ArrayList<>(all.subList(from, Math.min(all.size(), from + page.getPageSize())));
  }

  private Page<StaffAssignmentResult> view(Page<StaffAssignmentRow> rows) {
    Map<UUID, StaffAssignmentResult> byId =
        views.of(rows.getContent()).stream()
            .collect(Collectors.toMap(r -> r.assignment().id(), Function.identity()));
    return rows.map(r -> byId.get(r.assignment().id()));
  }

  /** The page with {@code fallback} when the caller named no sort key. */
  private static Pageable sorted(Pageable page, Sort fallback) {
    boolean onlyTieBreaker =
        page.getSort().stream().allMatch(order -> "id".equals(order.getProperty()));
    return onlyTieBreaker
        ? PageRequest.of(page.getPageNumber(), page.getPageSize(), fallback)
        : page;
  }

  private Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }
}
