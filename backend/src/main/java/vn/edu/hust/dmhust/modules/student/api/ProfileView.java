package vn.edu.hust.dmhust.modules.student.api;

import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;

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
  public static ProfileView from(
      vn.edu.hust.dmhust.modules.student.application.profile.result.ProfileResult result) {
    return new ProfileView(
        result.accountId(),
        result.email(),
        result.studentId(),
        result.fullName(),
        result.phone(),
        result.faculty(),
        result.academicProgram(),
        result.enrollmentStatus(),
        result.gender(),
        result.status(),
        result.submittedAt(),
        result.rejectionReason(),
        result.version());
  }
}
