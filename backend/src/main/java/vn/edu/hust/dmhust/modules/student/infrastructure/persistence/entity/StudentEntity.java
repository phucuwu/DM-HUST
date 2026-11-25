package vn.edu.hust.dmhust.modules.student.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.domain.EnrollmentStatus;
import vn.edu.hust.dmhust.modules.student.domain.Gender;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;

/**
 * A student profile ({@code student}, ERD v1 §4), keyed by the student's account. A row exists only
 * once a profile is submitted. {@code version} is the review token (research B10): a stale review
 * fails instead of overwriting a newer submission.
 */
// TRACE: US-S1-F02-013 AC-S1-F02-013-03
@Entity
@Table(name = "student")
public class StudentEntity {

  @Id
  @Column(name = "account_id")
  private UUID accountId;

  @Column(name = "classification", nullable = false, length = 20, updatable = false)
  private String classification = "STUDENT";

  @Column(name = "student_id", nullable = false, length = 20)
  private String studentId;

  @Column(name = "full_name", nullable = false, length = 200)
  private String fullName;

  @Column(name = "full_name_search", length = 200)
  private String fullNameSearch;

  @Column(name = "phone", length = 20)
  private String phone;

  @Column(name = "faculty", length = 200)
  private String faculty;

  @Column(name = "academic_program", length = 200)
  private String academicProgram;

  @Enumerated(EnumType.STRING)
  @Column(name = "enrollment_status", length = 20)
  private EnrollmentStatus enrollmentStatus;

  @Enumerated(EnumType.STRING)
  @Column(name = "gender", length = 20)
  private Gender gender;

  @Enumerated(EnumType.STRING)
  @Column(name = "profile_status", nullable = false, length = 20)
  private ProfileStatus profileStatus;

  @Column(name = "submitted_at", nullable = false)
  private Instant submittedAt;

  @Column(name = "reviewed_at")
  private Instant reviewedAt;

  @Column(name = "reviewed_by")
  private UUID reviewedBy;

  @Column(name = "rejection_reason", columnDefinition = "text")
  private String rejectionReason;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "created_by", updatable = false)
  private UUID createdBy;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Column(name = "updated_by")
  private UUID updatedBy;

  @Version
  @Column(name = "version", nullable = false)
  private long version;

  // TRACE: US-S1-F02-013 AC-S1-F02-013-03
  protected StudentEntity() {}

  /** A newly submitted, PENDING profile of {@code accountId}, submitted by that student. */
  public static StudentEntity submitted(
      UUID accountId, String studentId, String fullName, String fullNameSearch, Instant now) {
    StudentEntity s = new StudentEntity();
    s.accountId = Objects.requireNonNull(accountId);
    s.studentId = Objects.requireNonNull(studentId);
    s.fullName = Objects.requireNonNull(fullName);
    s.fullNameSearch = fullNameSearch;
    s.profileStatus = ProfileStatus.PENDING;
    s.submittedAt = now;
    s.createdAt = now;
    s.createdBy = accountId;
    s.updatedAt = now;
    s.updatedBy = accountId;
    return s;
  }

  public UUID getAccountId() {
    return accountId;
  }

  public String getStudentId() {
    return studentId;
  }

  public String getFullName() {
    return fullName;
  }

  public String getFullNameSearch() {
    return fullNameSearch;
  }

  public String getPhone() {
    return phone;
  }

  public String getFaculty() {
    return faculty;
  }

  public String getAcademicProgram() {
    return academicProgram;
  }

  public EnrollmentStatus getEnrollmentStatus() {
    return enrollmentStatus;
  }

  public Gender getGender() {
    return gender;
  }

  public ProfileStatus getProfileStatus() {
    return profileStatus;
  }

  public Instant getSubmittedAt() {
    return submittedAt;
  }

  public Instant getReviewedAt() {
    return reviewedAt;
  }

  public UUID getReviewedBy() {
    return reviewedBy;
  }

  public String getRejectionReason() {
    return rejectionReason;
  }

  public long getVersion() {
    return version;
  }
}
