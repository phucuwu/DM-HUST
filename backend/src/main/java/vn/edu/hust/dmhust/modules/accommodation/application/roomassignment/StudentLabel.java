package vn.edu.hust.dmhust.modules.accommodation.application.roomassignment;

import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.contract.StudentLabels;

/** A student as staff see them here: the Student ID and name, both null when unknown. */
public record StudentLabel(UUID accountId, String studentId, String fullName) {

  public static StudentLabel of(StudentLabels.Label label) {
    return switch (label) {
      case StudentLabels.Label.Known k ->
          new StudentLabel(k.accountId(), k.studentId(), k.fullName());
      case StudentLabels.Label.Unknown u -> new StudentLabel(u.accountId(), null, null);
    };
  }
}
