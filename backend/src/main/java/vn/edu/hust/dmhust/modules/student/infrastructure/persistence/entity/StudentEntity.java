package vn.edu.hust.dmhust.modules.student.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.domain.ProfileInput;
import vn.edu.hust.dmhust.modules.student.domain.ProfileRow;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;

/** JPA mapping for {@code student} (changesets student-001 and student-002). */
@Entity
@Table(name = "student")
public class StudentEntity {

  @Id
  @Column(name = "account_id", nullable = false)
  private UUID accountId;

  @Column(name = "classification", nullable = false, length = 20, updatable = false)
  private String classification;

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

  @Column(name = "enrollment_status", length = 20)
  private String enrollmentStatus;

  @Column(name = "gender", length = 20)
  private String gender;

  @Enumerated(EnumType.STRING)
  @Column(name = "profile_status", nullable = false, length = 20)
  private ProfileStatus profileStatus;

  @Column(name = "submitted_at", nullable = false)
  private Instant submittedAt;

  @Column(name = "reviewed_at")
  private Instant reviewedAt;

  @Column(name = "reviewed_by")
  private UUID reviewedBy;

  @Column(name = "reviewed_by_role")
  private String reviewedByRole;

  @Column(name = "rejection_reason", columnDefinition = "text")
  private String rejectionReason;

  @Column(name = "history_last_viewed_at")
  private Instant historyLastViewedAt;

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

  protected StudentEntity() {}

  public ProfileRow toRow() {
    return new ProfileRow(
        accountId,
        new ProfileInput(
            studentId, fullName, phone, faculty, academicProgram, enrollmentStatus, gender),
        profileStatus,
        submittedAt,
        reviewedAt,
        reviewedBy,
        reviewedByRole,
        rejectionReason,
        version);
  }

  public UUID getAccountId() {
    return accountId;
  }

  public ProfileStatus getProfileStatus() {
    return profileStatus;
  }

  public Instant getHistoryLastViewedAt() {
    return historyLastViewedAt;
  }
}
