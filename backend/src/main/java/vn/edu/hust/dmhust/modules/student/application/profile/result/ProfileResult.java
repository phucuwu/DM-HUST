package vn.edu.hust.dmhust.modules.student.application.profile.result;

import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;
import vn.edu.hust.dmhust.modules.student.domain.repository.read.ProfileRow;

/** A profile as the {@code StudentProfile} schema shows it. */
public record ProfileResult(
    UUID accountId,
    String email,
    String studentId,
    String fullName,
    String phone,
    String faculty,
    String academicProgram,
    String enrollmentStatus,
    String gender,
    ProfileStatus status,
    Instant submittedAt,
    String rejectionReason,
    long version) {

  public static ProfileResult of(ProfileRow row, String email) {
    return new ProfileResult(
        row.accountId(),
        email,
        row.fields().studentId(),
        row.fields().fullName(),
        row.fields().phone(),
        row.fields().faculty(),
        row.fields().academicProgram(),
        row.fields().enrollmentStatus(),
        row.fields().gender(),
        row.status(),
        row.submittedAt(),
        row.rejectionReason(),
        row.version());
  }
}
