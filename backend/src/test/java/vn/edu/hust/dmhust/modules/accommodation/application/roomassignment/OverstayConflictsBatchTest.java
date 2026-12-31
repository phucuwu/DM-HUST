package vn.edu.hust.dmhust.modules.accommodation.application.roomassignment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.AccommodationActor;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.StaffScope;
import vn.edu.hust.dmhust.modules.accommodation.application.cancellationrequest.StaffRequestViews;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.PresenceReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ResidencyEventReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffAssignmentReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffAssignmentRow;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffRequestReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.residency.PresenceRules;
import vn.edu.hust.dmhust.modules.accommodation.application.residency.PresenceRules.ReservationCheck;
import vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentStatus;
import vn.edu.hust.dmhust.modules.accommodation.domain.ReservationInterval;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomAssignment;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomReservation;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock.CapacitySegment;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock.RoomCapacityFacts;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock.RoomFacts;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery.RoomLabel;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.modules.student.contract.StudentLabels;

/**
 * Verifies {@link ReadStaffAssignmentHandler#overstayConflicts} and {@link
 * PresenceRules#blockedIds} issue O(1) batched queries and match {@link PresenceRules#fits}.
 */
class OverstayConflictsBatchTest {

  private static final Instant NOW = Instant.parse("2027-07-10T00:00:00Z");

  @Test
  @Tag("AC-S2-F14-007-03")
  void overstayConflictsUsesConstantBatchedQueriesAcross400Rooms() {
    int roomCount = 400;
    UUID staff = UUID.randomUUID();
    Set<UUID> scopeRooms = new HashSet<>();
    List<StaffAssignmentRow> overstayingRows = new ArrayList<>();
    List<StaffAssignmentRow> allocatedRows = new ArrayList<>();
    Map<UUID, List<RoomReservation>> occupants = new HashMap<>();
    Map<UUID, RoomFacts> roomFacts = new HashMap<>();
    Map<UUID, RoomLabel> labels = new HashMap<>();

    for (int i = 0; i < roomCount; i++) {
      UUID roomId = UUID.randomUUID();
      scopeRooms.add(roomId);
      labels.put(
          roomId,
          new RoomLabel(
              roomId, UUID.randomUUID(), "B1", "3", String.format("%03d", i), "AVAILABLE"));
      UUID overstayer = UUID.randomUUID();
      RoomAssignment stay =
          assignment(
              roomId,
              overstayer,
              AssignmentStatus.CHECKED_IN,
              LocalDate.of(2027, 1, 1),
              LocalDate.of(2027, 6, 30),
              Instant.parse("2027-01-01T00:00:00Z"),
              Instant.parse("2027-06-30T17:00:00Z"));
      overstayingRows.add(new StaffAssignmentRow(stay, 1L, NOW.minusSeconds(100)));

      List<RoomReservation> roomOccupants = new ArrayList<>();
      roomOccupants.add(
          new RoomReservation(overstayer, AssignmentStatus.CHECKED_IN, stay.reservation()));

      for (int j = 0; j < 2; j++) {
        UUID incoming = UUID.randomUUID();
        RoomAssignment alloc =
            assignment(
                roomId,
                incoming,
                AssignmentStatus.ALLOCATED,
                LocalDate.of(2027, 7, 1),
                LocalDate.of(2027, 12, 31),
                Instant.parse("2027-07-01T00:00:00Z"),
                Instant.parse("2027-12-31T17:00:00Z"));
        allocatedRows.add(new StaffAssignmentRow(alloc, 1L, NOW.minusSeconds(50)));
        roomOccupants.add(
            new RoomReservation(incoming, AssignmentStatus.ALLOCATED, alloc.reservation()));
      }
      occupants.put(roomId, roomOccupants);
      // Capacity of 2 beds means 1 overstayer + 2 incoming = conflict.
      roomFacts.put(
          roomId,
          new RoomFacts(
              roomId,
              UUID.randomUUID(),
              "AVAILABLE",
              List.of(),
              List.of(
                  new CapacitySegment(
                      2,
                      Instant.parse("2026-01-01T00:00:00Z"),
                      Instant.parse("2028-01-01T00:00:00Z")))));
    }

    AccommodationActor actor = mock(AccommodationActor.class);
    StaffScope scope = mock(StaffScope.class);
    StaffAssignmentReadRepository assignments = mock(StaffAssignmentReadRepository.class);
    PresenceReadRepository presenceRepo = mock(PresenceReadRepository.class);
    RoomCapacityLock capacityLock = mock(RoomCapacityLock.class);
    RoomDirectoryQuery directory = mock(RoomDirectoryQuery.class);
    StudentLabels students = mock(StudentLabels.class);

    when(actor.require(Operation.ASSIGNMENT_READ)).thenReturn(staff);
    when(scope.rooms(staff, null)).thenReturn(scopeRooms);
    when(assignments.overstaying(scopeRooms, NOW)).thenReturn(overstayingRows);
    when(assignments.allocated(anySet())).thenReturn(allocatedRows);
    when(presenceRepo.occupantsOf(anySet(), any())).thenReturn(occupants);
    when(capacityLock.read(anySet(), any(), any())).thenReturn(new RoomCapacityFacts(roomFacts));
    when(directory.labels(anySet())).thenReturn(labels);
    when(students.of(anyList()))
        .thenAnswer(inv -> {
          List<UUID> ids = inv.getArgument(0);
          Map<UUID, StudentLabels.Label> out = new HashMap<>();
          for (UUID id : ids) {
            out.put(id, new StudentLabels.Label.Unknown(id));
          }
          return out;
        });
    when(assignments.skipsOf(anyList())).thenReturn(Map.of());

    PresenceRules presence = new PresenceRules(presenceRepo, capacityLock);
    StaffAssignmentViews views = new StaffAssignmentViews(assignments, directory, students);
    ReadStaffAssignmentHandler handler =
        new ReadStaffAssignmentHandler(
            actor,
            scope,
            assignments,
            mock(ResidencyEventReadRepository.class),
            mock(StaffRequestReadRepository.class),
            views,
            mock(StaffRequestViews.class),
            presence,
            directory,
            mock(StudentEligibility.class),
            Clock.fixed(NOW, ZoneOffset.UTC));

    Page<OverstayConflictResult> page = handler.overstayConflicts(PageRequest.of(0, 20));

    assertThat(page.getTotalElements()).isEqualTo(roomCount);
    assertThat(page.getContent()).hasSize(20);
    // 1 batched occupant read + 1 batched capacity read (never per-assignment calls).
    verify(presenceRepo, times(1)).occupantsOf(anySet(), any());
    verify(presenceRepo, never()).othersIn(any(), any(), any());
    verify(capacityLock, times(1)).read(anySet(), any(), any());
    // Views hydrated once for all rows on the page (never twice per room).
    verify(students, times(1)).of(anyList());
    verify(assignments, times(1)).skipsOf(anyList());
    verify(directory, times(2)).labels(anySet());
  }

  @Test
  @Tag("AC-S2-F14-007-03")
  void blockedIdsMatchesSingleAssignmentFitsAcrossMixedCapacityChanges() {
    UUID roomA = UUID.randomUUID();
    UUID roomB = UUID.randomUUID();
    UUID s1 = UUID.randomUUID();
    UUID s2 = UUID.randomUUID();
    UUID s3 = UUID.randomUUID();
    Instant mid = Instant.parse("2027-08-01T00:00:00Z");
    Instant end = Instant.parse("2027-12-31T00:00:00Z");

    RoomReservation overstayerA =
        new RoomReservation(
            s1,
            AssignmentStatus.CHECKED_IN,
            new ReservationInterval(Instant.parse("2027-01-01T00:00:00Z"), NOW.minusSeconds(1)));
    RoomReservation overstayerB =
        new RoomReservation(
            s1,
            AssignmentStatus.CHECKED_IN,
            new ReservationInterval(Instant.parse("2027-01-01T00:00:00Z"), NOW.minusSeconds(1)));
    Map<UUID, List<RoomReservation>> occupants =
        Map.of(roomA, List.of(overstayerA), roomB, List.of(overstayerB));
    // Room A drops from 2 beds to 1 bed mid-interval -> blocks s2. Room B stays at 2 beds -> fits.
    Map<UUID, RoomFacts> facts =
        Map.of(
            roomA,
            new RoomFacts(
                roomA,
                UUID.randomUUID(),
                "AVAILABLE",
                List.of(),
                List.of(
                    new CapacitySegment(2, NOW.minusSeconds(3600), mid),
                    new CapacitySegment(1, mid, end.plusSeconds(3600)))),
            roomB,
            new RoomFacts(
                roomB,
                UUID.randomUUID(),
                "AVAILABLE",
                List.of(),
                List.of(new CapacitySegment(2, NOW.minusSeconds(3600), end.plusSeconds(3600)))));

    PresenceReadRepository repo = mock(PresenceReadRepository.class);
    RoomCapacityLock lock = mock(RoomCapacityLock.class);
    when(repo.occupantsOf(anySet(), any())).thenReturn(occupants);
    when(repo.othersIn(roomA, s2, NOW)).thenReturn(List.of(overstayerA));
    when(repo.othersIn(roomB, s3, NOW)).thenReturn(List.of(overstayerB));
    when(lock.read(anySet(), any(), any())).thenReturn(new RoomCapacityFacts(facts));

    PresenceRules rules = new PresenceRules(repo, lock);
    ReservationInterval stay = new ReservationInterval(NOW, end);
    UUID idA = UUID.randomUUID();
    UUID idB = UUID.randomUUID();

    boolean fitsA = rules.fits(roomA, s2, stay, NOW);
    boolean fitsB = rules.fits(roomB, s3, stay, NOW);
    Set<UUID> blocked =
        rules.blockedIds(
            List.of(
                new ReservationCheck(idA, roomA, s2, stay),
                new ReservationCheck(idB, roomB, s3, stay)),
            NOW);

    assertThat(fitsA).isFalse();
    assertThat(fitsB).isTrue();
    assertThat(blocked).containsExactly(idA);
  }

  @Test
  @Tag("AC-S2-F14-007-03")
  void overstayConflictsChunksStudentLabelsAbove1000DistinctStudents() {
    int roomCount = 100;
    UUID staff = UUID.randomUUID();
    Set<UUID> scopeRooms = new HashSet<>();
    List<StaffAssignmentRow> overstayingRows = new ArrayList<>();
    List<StaffAssignmentRow> allocatedRows = new ArrayList<>();
    Map<UUID, List<RoomReservation>> occupants = new HashMap<>();
    Map<UUID, RoomFacts> roomFacts = new HashMap<>();
    Map<UUID, RoomLabel> labels = new HashMap<>();

    for (int i = 0; i < roomCount; i++) {
      UUID roomId = UUID.randomUUID();
      scopeRooms.add(roomId);
      labels.put(
          roomId,
          new RoomLabel(
              roomId, UUID.randomUUID(), "B2", "4", String.format("%03d", i), "AVAILABLE"));
      List<RoomReservation> roomOccupants = new ArrayList<>();
      for (int k = 0; k < 6; k++) {
        UUID overstayer = UUID.randomUUID();
        RoomAssignment stay =
            assignment(
                roomId,
                overstayer,
                AssignmentStatus.CHECKED_IN,
                LocalDate.of(2027, 1, 1),
                LocalDate.of(2027, 6, 30),
                Instant.parse("2027-01-01T00:00:00Z"),
                Instant.parse("2027-06-30T17:00:00Z"));
        overstayingRows.add(new StaffAssignmentRow(stay, 1L, NOW.minusSeconds(100)));
        roomOccupants.add(
            new RoomReservation(overstayer, AssignmentStatus.CHECKED_IN, stay.reservation()));
      }
      for (int j = 0; j < 6; j++) {
        UUID incoming = UUID.randomUUID();
        RoomAssignment alloc =
            assignment(
                roomId,
                incoming,
                AssignmentStatus.ALLOCATED,
                LocalDate.of(2027, 7, 1),
                LocalDate.of(2027, 12, 31),
                Instant.parse("2027-07-01T00:00:00Z"),
                Instant.parse("2027-12-31T17:00:00Z"));
        allocatedRows.add(new StaffAssignmentRow(alloc, 1L, NOW.minusSeconds(50)));
        roomOccupants.add(
            new RoomReservation(incoming, AssignmentStatus.ALLOCATED, alloc.reservation()));
      }
      occupants.put(roomId, roomOccupants);
      // 6 beds: 6 overstayers + 6 incoming students all conflict -> 1,200 distinct students.
      roomFacts.put(
          roomId,
          new RoomFacts(
              roomId,
              UUID.randomUUID(),
              "AVAILABLE",
              List.of(),
              List.of(
                  new CapacitySegment(
                      6,
                      Instant.parse("2026-01-01T00:00:00Z"),
                      Instant.parse("2028-01-01T00:00:00Z")))));
    }

    AccommodationActor actor = mock(AccommodationActor.class);
    StaffScope scope = mock(StaffScope.class);
    StaffAssignmentReadRepository assignments = mock(StaffAssignmentReadRepository.class);
    PresenceReadRepository presenceRepo = mock(PresenceReadRepository.class);
    RoomCapacityLock capacityLock = mock(RoomCapacityLock.class);
    RoomDirectoryQuery directory = mock(RoomDirectoryQuery.class);
    StudentLabels students = mock(StudentLabels.class);
    List<Integer> batchSizes = new ArrayList<>();

    when(actor.require(Operation.ASSIGNMENT_READ)).thenReturn(staff);
    when(scope.rooms(staff, null)).thenReturn(scopeRooms);
    when(assignments.overstaying(scopeRooms, NOW)).thenReturn(overstayingRows);
    when(assignments.allocated(anySet())).thenReturn(allocatedRows);
    when(presenceRepo.occupantsOf(anySet(), any())).thenReturn(occupants);
    when(capacityLock.read(anySet(), any(), any())).thenReturn(new RoomCapacityFacts(roomFacts));
    when(directory.labels(anySet())).thenReturn(labels);
    when(students.of(anyList()))
        .thenAnswer(inv -> {
          List<UUID> ids = inv.getArgument(0);
          if (ids.size() > 1000) {
            throw new IllegalArgumentException(
                "At most 1000 account ids per call, got " + ids.size());
          }
          batchSizes.add(ids.size());
          Map<UUID, StudentLabels.Label> out = new HashMap<>();
          for (UUID id : ids) {
            out.put(id, new StudentLabels.Label.Unknown(id));
          }
          return out;
        });
    when(assignments.skipsOf(anyList())).thenReturn(Map.of());

    PresenceRules presence = new PresenceRules(presenceRepo, capacityLock);
    StaffAssignmentViews views = new StaffAssignmentViews(assignments, directory, students);
    ReadStaffAssignmentHandler handler =
        new ReadStaffAssignmentHandler(
            actor,
            scope,
            assignments,
            mock(ResidencyEventReadRepository.class),
            mock(StaffRequestReadRepository.class),
            views,
            mock(StaffRequestViews.class),
            presence,
            directory,
            mock(StudentEligibility.class),
            Clock.fixed(NOW, ZoneOffset.UTC));

    Page<OverstayConflictResult> page = handler.overstayConflicts(PageRequest.of(0, 100));

    assertThat(page.getTotalElements()).isEqualTo(100);
    assertThat(page.getContent()).hasSize(100);
    assertThat(batchSizes).containsExactly(1000, 200);
    verify(students, times(2)).of(anyList());
    verify(assignments, times(1)).skipsOf(anyList());
    assertThat(page.getContent())
        .allSatisfy(item -> {
          assertThat(item.overstaying()).hasSize(6);
          assertThat(item.conflicting()).hasSize(6);
        });
  }

  private static RoomAssignment assignment(
      UUID roomId,
      UUID studentId,
      AssignmentStatus status,
      LocalDate start,
      LocalDate expectedEnd,
      Instant effectiveStart,
      Instant reservedUntil) {
    return new RoomAssignment(
        UUID.randomUUID(),
        roomId,
        studentId,
        null,
        null,
        status == AssignmentStatus.CHECKED_IN ? UUID.randomUUID() : null,
        status,
        start,
        expectedEnd,
        new ReservationInterval(effectiveStart, reservedUntil),
        status == AssignmentStatus.CHECKED_IN ? effectiveStart : null,
        null,
        null,
        null,
        null);
  }
}
