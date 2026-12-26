package vn.edu.hust.dmhust.modules.accommodation.api.response;

import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.StudentLabel;

/** {@code StudentLabel}: the Student ID and name are null for an unknown label. */
public record StudentLabelResponse(UUID accountId, String studentId, String fullName) {
  static StudentLabelResponse from(StudentLabel label) {
    return new StudentLabelResponse(label.accountId(), label.studentId(), label.fullName());
  }
}
