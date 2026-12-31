package vn.edu.hust.dmhust.modules.accommodation.application.roomassignment;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.CancellationRequestReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.CancellationRequestRow;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.OwnAssignmentRow;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.RoomAssignmentReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.AllocationRules;
import vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentStatus;
import vn.edu.hust.dmhust.modules.accommodation.domain.ReservationInterval;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery.RoomLabel;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * Reads of room assignments: housing's reservation guard (contract C-12), and a student's own
 * assignments (US-S2-F14-008).
 */
@Service
@Transactional(readOnly = true)
public class ReadRoomAssignmentHandler {

  /** The default order of a student's list (http-api.md S-1). */
  static final Sort DEFAULT_SORT = Sort.by(Sort.Order.desc("startDate"), Sort.Order.asc("id"));

  private final RoomAssignmentReadRepository assignments;
  private final CancellationRequestReadRepository requests;
  private final RoomDirectoryQuery rooms;
  private final IdentityQueries identity;
  private final BusinessCalendar calendar;
  private final Clock clock;

  public ReadRoomAssignmentHandler(
      RoomAssignmentReadRepository assignments,
      CancellationRequestReadRepository requests,
      RoomDirectoryQuery rooms,
      IdentityQueries identity,
      BusinessCalendar calendar,
      Clock clock) {
    this.assignments = assignments;
    this.requests = requests;
    this.rooms = rooms;
    this.identity = identity;
    this.calendar = calendar;
    this.clock = clock;
  }

  public boolean hasBlockingReservation(UUID roomId, LocalDate today) {
    return assignments.blocksInactive(roomId, today);
  }

  /** The most beds reserved at one time from {@code from} on (contract C-12). */
  public int peakReservations(UUID roomId, LocalDate from) {
    Instant start = from.atStartOfDay(calendar.zone()).toInstant();
    return AllocationRules.peak(start, clock.instant(), assignments.reservationsOf(roomId, start));
  }

  /** The label of the room the student holds on {@code today}, if any (contract C-07). */
  public Optional<RoomLabel> currentRoom(UUID studentAccountId, LocalDate today) {
    return assignments
        .currentRoomOf(studentAccountId, today)
        .map(room -> rooms.labels(Set.of(room)).get(room));
  }

  /**
   * B's overlap probe (contract C-13, {@code
   * specs/013-s2-applications/contracts/allocation-queue.md} r2 §6). Counts ALLOCATED and
   * CHECKED_IN assignments only. A CHECKED_IN one counts through its expected end date and no
   * further, as the reservation interval of AC-S2-F14-001-11 does; an unknown expected end overlaps
   * every later day. The days of both ranges are inclusive, so a stay starting the day after the
   * expected end does not overlap. It joins the caller's transaction and takes no lock: B holds the
   * per-student key (C-14), which every 2.05 write of that student also takes, so the answer cannot
   * change before B commits.
   *
   * <p>The requested days are converted to business-zone instants and compared with the reservation
   * interval columns.
   */
  // TRACE: US-S2-F14-001 AC-S2-F14-001-11 BR-RM-40
  public boolean hasOverlappingAssignment(
      UUID studentAccountId, LocalDate start, LocalDate endInclusive) {
    Objects.requireNonNull(studentAccountId, "studentAccountId");
    Objects.requireNonNull(start, "start");
    Objects.requireNonNull(endInclusive, "endInclusive");
    if (endInclusive.isBefore(start)) {
      throw new IllegalArgumentException("endInclusive is before start");
    }
    ReservationInterval stay = ReservationInterval.ofStay(start, endInclusive, calendar.zone());
    return assignments.overlapsStay(studentAccountId, stay.from(), stay.until());
  }

  /** One page of the caller's own assignments; without a sort key, newest start date first. */
  // TRACE: US-S2-F14-008 AC-S2-F14-008-01 AC-S2-F14-008-02 BR-AUTH-04 BR-RM-15 BR-RM-40
  // TRACE: US-S2-F14-008 AC-S2-F14-008-04
  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public Page<OwnRoomAssignmentResult> listOwn(Pageable page) {
    UUID student = student();
    Pageable sorted = withDefaultSort(page);
    Page<OwnAssignmentRow> rows = assignments.pageOwn(student, sorted);
    return new PageImpl<>(enrich(rows.getContent()), sorted, rows.getTotalElements());
  }

  /** The caller's own assignment; another student's id is not found, as a missing one is. */
  // TRACE: US-S2-F14-008 AC-S2-F14-008-01 AC-S2-F14-008-02 BR-AUTH-04 BR-RM-15 BR-RM-40
  // TRACE: US-S2-F14-008 AC-S2-F14-008-04
  // TRACE: US-S1-F02-005 AC-S1-F02-005-02 BR-AUTH-04
  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public OwnRoomAssignmentResult readOwn(UUID assignmentId) {
    OwnAssignmentRow row =
        assignments.findOwn(assignmentId, student()).orElseThrow(DomainException::notFound);
    return enrich(List.of(row)).getFirst();
  }

  /** The caller's own assignment that a residency event is about; any other event is not found. */
  // TRACE: US-S2-F17-002 AC-S2-F17-002-04
  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public OwnRoomAssignmentResult readOwnByEvent(UUID eventId) {
    OwnAssignmentRow row =
        assignments.findOwnByEvent(eventId, student()).orElseThrow(DomainException::notFound);
    return enrich(List.of(row)).getFirst();
  }

  /**
   * Whether an assignment is a reservation still to come: ALLOCATED, and today in business time is
   * not after its expected end date, or it has none. For an ALLOCATED row this equals {@code now <
   * reserved_until} (15-approval-record-s2-f14 Q-FE-1). It adds no physical occupancy.
   */
  boolean upcoming(OwnAssignmentRow row, LocalDate today) {
    return row.status() == AssignmentStatus.ALLOCATED
        && (row.expectedEndDate() == null || !today.isAfter(row.expectedEndDate()));
  }

  /** Labels and requests in one query each per page, never one per row. */
  private List<OwnRoomAssignmentResult> enrich(List<OwnAssignmentRow> rows) {
    if (rows.isEmpty()) {
      return List.of();
    }
    Set<UUID> roomIds = new LinkedHashSet<>();
    List<UUID> ids = new ArrayList<>();
    for (OwnAssignmentRow row : rows) {
      roomIds.add(row.roomId());
      ids.add(row.id());
    }
    Map<UUID, RoomDirectoryQuery.RoomLabel> labels = rooms.labels(roomIds);
    Map<UUID, List<CancellationRequestRow>> byAssignment = new LinkedHashMap<>();
    for (CancellationRequestRow request : requests.requestsOf(ids)) {
      byAssignment.computeIfAbsent(request.assignmentId(), k -> new ArrayList<>()).add(request);
    }
    LocalDate today = calendar.today();
    List<OwnRoomAssignmentResult> results = new ArrayList<>(rows.size());
    for (OwnAssignmentRow row : rows) {
      RoomDirectoryQuery.RoomLabel label = labels.get(row.roomId());
      if (label == null) {
        throw new IllegalStateException("No label for the room of assignment " + row.id());
      }
      results.add(
          new OwnRoomAssignmentResult(
              row, label, upcoming(row, today), byAssignment.getOrDefault(row.id(), List.of())));
    }
    return results;
  }

  private static Pageable withDefaultSort(Pageable page) {
    boolean onlyTieBreaker =
        page.getSort().stream().allMatch(order -> "id".equals(order.getProperty()));
    return onlyTieBreaker
        ? PageRequest.of(page.getPageNumber(), page.getPageSize(), DEFAULT_SORT)
        : page;
  }

  private UUID student() {
    return identity
        .current()
        .filter(CurrentAccount::isStudent)
        .map(CurrentAccount::accountId)
        .orElseThrow(
            () -> DomainException.unauthenticated("AUTH_REQUIRED", "Authentication is required."));
  }
}
