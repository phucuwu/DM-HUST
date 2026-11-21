package vn.edu.hust.dmhust.modules.student.application;

import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;
import vn.edu.hust.dmhust.modules.student.infrastructure.persistence.StudentStatements;

/** A profile as the {@code StudentProfile} schema shows it. */
public record ProfileView(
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

  static ProfileView of(StudentStatements.ProfileRow row, String email) {
    return new ProfileView(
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
