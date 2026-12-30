package vn.edu.hust.dmhust.modules.accommodation.application.clearance;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ClearanceReviewItemRow;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ClearanceRow;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.StudentLabel;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery.RoomLabel;
import vn.edu.hust.dmhust.modules.student.contract.StudentLabels;

/** Adds the labels staff see to clearances and review items, one query each per list. */
@Component
public class ClearanceViews {

  private final RoomDirectoryQuery directory;
  private final StudentLabels students;

  public ClearanceViews(RoomDirectoryQuery directory, StudentLabels students) {
    this.directory = directory;
    this.students = students;
  }

  List<ClearanceResult> ofClearances(List<ClearanceRow> rows) {
    return labelled(
        rows, ClearanceRow::roomId, ClearanceRow::studentAccountId, ClearanceResult::new);
  }

  List<ClearanceReviewItemResult> ofItems(List<ClearanceReviewItemRow> rows) {
    return labelled(
        rows,
        ClearanceReviewItemRow::roomId,
        ClearanceReviewItemRow::studentAccountId,
        ClearanceReviewItemResult::new);
  }

  private interface Labelled<R, T> {
    T of(R row, RoomLabel room, StudentLabel student);
  }

  private <R, T> List<T> labelled(
      List<R> rows, Function<R, UUID> room, Function<R, UUID> student, Labelled<R, T> result) {
    if (rows.isEmpty()) {
      return List.of();
    }
    Map<UUID, RoomLabel> rooms =
        directory.labels(rows.stream().map(room).collect(Collectors.toSet()));
    Map<UUID, StudentLabels.Label> labels =
        students.of(rows.stream().map(student).distinct().toList());
    return rows.stream()
        .map(row ->
            result.of(
                row, rooms.get(room.apply(row)), StudentLabel.of(labels.get(student.apply(row)))))
        .toList();
  }
}
