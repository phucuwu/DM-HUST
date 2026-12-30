package vn.edu.hust.dmhust.modules.accommodation.application.roomassignment;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffAssignmentReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffAssignmentRow;
import vn.edu.hust.dmhust.modules.accommodation.domain.AllocationSkip;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery.RoomLabel;
import vn.edu.hust.dmhust.modules.student.contract.StudentLabels;

/** Adds the labels and skips staff see to assignments, one query each per list. */
@Component
public class StaffAssignmentViews {

  /** The most distinct ids one {@link StudentLabels#of} call accepts. */
  private static final int LABEL_BATCH = 1000;

  private final StaffAssignmentReadRepository assignments;
  private final RoomDirectoryQuery directory;
  private final StudentLabels students;

  public StaffAssignmentViews(
      StaffAssignmentReadRepository assignments,
      RoomDirectoryQuery directory,
      StudentLabels students) {
    this.assignments = assignments;
    this.directory = directory;
    this.students = students;
  }

  /** The assignment as the caller's transaction has just stored it. */
  public StaffAssignmentResult stored(UUID assignmentId) {
    return of(List.of(assignments.find(assignmentId).orElseThrow())).getFirst();
  }

  public List<StaffAssignmentResult> of(List<StaffAssignmentRow> rows) {
    if (rows.isEmpty()) {
      return List.of();
    }
    Map<UUID, RoomLabel> rooms =
        directory.labels(
            rows.stream().map(r -> r.assignment().roomId()).collect(Collectors.toSet()));
    List<UUID> studentIds =
        rows.stream().map(r -> r.assignment().studentAccountId()).distinct().toList();
    Map<UUID, StudentLabels.Label> labels = new HashMap<>(studentIds.size());
    for (int from = 0; from < studentIds.size(); from += LABEL_BATCH) {
      labels.putAll(
          students.of(studentIds.subList(from, Math.min(studentIds.size(), from + LABEL_BATCH))));
    }
    Map<UUID, List<AllocationSkip>> skips =
        assignments.skipsOf(rows.stream().map(r -> r.assignment().id()).toList());
    return rows.stream()
        .map(r ->
            new StaffAssignmentResult(
                r.assignment(),
                r.version(),
                r.createdAt(),
                rooms.get(r.assignment().roomId()),
                StudentLabel.of(labels.get(r.assignment().studentAccountId())),
                skips.getOrDefault(r.assignment().id(), List.of())))
        .toList();
  }
}
