package vn.edu.hust.dmhust.modules.accommodation.application.cancellationrequest;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffRequestReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffRequestRow;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.StudentLabel;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery.RoomLabel;
import vn.edu.hust.dmhust.modules.student.contract.StudentLabels;

/** Adds the labels staff see to cancellation requests, one query each per list. */
@Component
public class StaffRequestViews {

  private final StaffRequestReadRepository requests;
  private final RoomDirectoryQuery directory;
  private final StudentLabels students;

  public StaffRequestViews(
      StaffRequestReadRepository requests, RoomDirectoryQuery directory, StudentLabels students) {
    this.requests = requests;
    this.directory = directory;
    this.students = students;
  }

  /** The request as the caller's transaction has just stored it. */
  StaffRequestResult stored(UUID requestId) {
    return of(List.of(requests.find(requestId).orElseThrow())).getFirst();
  }

  public List<StaffRequestResult> of(List<StaffRequestRow> rows) {
    if (rows.isEmpty()) {
      return List.of();
    }
    Map<UUID, RoomLabel> rooms =
        directory.labels(rows.stream().map(StaffRequestRow::roomId).collect(Collectors.toSet()));
    Map<UUID, StudentLabels.Label> labels =
        students.of(rows.stream().map(StaffRequestRow::studentAccountId).distinct().toList());
    return rows.stream()
        .map(r ->
            new StaffRequestResult(
                r, rooms.get(r.roomId()), StudentLabel.of(labels.get(r.studentAccountId()))))
        .toList();
  }
}
