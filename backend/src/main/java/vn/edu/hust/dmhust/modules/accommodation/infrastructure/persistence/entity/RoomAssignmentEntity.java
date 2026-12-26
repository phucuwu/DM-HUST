package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentStatus;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomAssignment;

/**
 * A row of {@code room_assignment} (changesets accommodation-001 and accommodation-004 to 011). S3
 * only inserts rows; the stay, end and cancellation columns are mapped with the slice that writes
 * them.
 */
@Entity
@Table(name = "room_assignment")
public class RoomAssignmentEntity {

  @Id private UUID id;

  @Column(name = "room_id", nullable = false)
  private UUID roomId;

  @Column(name = "student_account_id", nullable = false)
  private UUID studentAccountId;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 20)
  private AssignmentStatus status;

  @Column(name = "start_date", nullable = false)
  private LocalDate startDate;

  @Column(name = "expected_end_date")
  private LocalDate expectedEndDate;

  @Column(name = "effective_start_at", nullable = false)
  private Instant effectiveStartAt;

  @Column(name = "reserved_until")
  private Instant reservedUntil;

  @Column(name = "application_id", updatable = false)
  private UUID applicationId;

  @Column(name = "checked_in_at")
  private Instant checkedInAt;

  @Column(name = "checked_out_at")
  private Instant checkedOutAt;

  @Column(name = "cancelled_at")
  private Instant cancelledAt;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "created_by")
  private UUID createdBy;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Column(name = "updated_by")
  private UUID updatedBy;

  @Version
  @Column(name = "version", nullable = false)
  private long version;

  protected RoomAssignmentEntity() {}

  public static RoomAssignmentEntity created(RoomAssignment assignment, UUID actor, Instant now) {
    RoomAssignmentEntity entity = new RoomAssignmentEntity();
    entity.id = assignment.id();
    entity.roomId = assignment.roomId();
    entity.studentAccountId = assignment.studentAccountId();
    entity.applicationId = assignment.applicationId();
    entity.status = assignment.status();
    entity.startDate = assignment.startDate();
    entity.expectedEndDate = assignment.expectedEndDate();
    entity.effectiveStartAt = assignment.reservation().from();
    entity.reservedUntil = assignment.reservation().until();
    entity.createdAt = now;
    entity.createdBy = actor;
    entity.updatedAt = now;
    entity.updatedBy = actor;
    return entity;
  }

  public UUID getId() {
    return id;
  }

  public long getVersion() {
    return version;
  }

  public UUID getRoomId() {
    return roomId;
  }

  public AssignmentStatus getStatus() {
    return status;
  }

  public LocalDate getStartDate() {
    return startDate;
  }

  public LocalDate getExpectedEndDate() {
    return expectedEndDate;
  }
}
