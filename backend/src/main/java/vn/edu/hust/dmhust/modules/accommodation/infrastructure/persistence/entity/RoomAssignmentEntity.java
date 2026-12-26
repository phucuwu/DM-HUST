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
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationKind;
import vn.edu.hust.dmhust.modules.accommodation.domain.EndReason;
import vn.edu.hust.dmhust.modules.accommodation.domain.ReservationInterval;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomAssignment;

/**
 * A row of {@code room_assignment} (changesets accommodation-001, accommodation-004 to 011 and
 * accommodation-015 and 017).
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

  @Column(name = "previous_assignment_id")
  private UUID previousAssignmentId;

  @Column(name = "stay_id")
  private UUID stayId;

  @Column(name = "checked_in_at")
  private Instant checkedInAt;

  @Column(name = "checked_out_at")
  private Instant checkedOutAt;

  @Enumerated(EnumType.STRING)
  @Column(name = "end_reason", length = 20)
  private EndReason endReason;

  @Column(name = "cancelled_at")
  private Instant cancelledAt;

  @Enumerated(EnumType.STRING)
  @Column(name = "cancellation_kind", length = 20)
  private CancellationKind cancellationKind;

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
    entity.startDate = assignment.startDate();
    entity.createdAt = now;
    entity.createdBy = actor;
    entity.apply(assignment, actor, now);
    return entity;
  }

  /** Copies the mutable state of {@code assignment}, whose identity must match this row. */
  public void apply(RoomAssignment assignment, UUID actor, Instant now) {
    if (!id.equals(assignment.id())) {
      throw new IllegalArgumentException("assignment id does not match the row");
    }
    previousAssignmentId = assignment.previousAssignmentId();
    stayId = assignment.stayId();
    status = assignment.status();
    expectedEndDate = assignment.expectedEndDate();
    effectiveStartAt = assignment.reservation().from();
    reservedUntil = assignment.reservation().until();
    checkedInAt = assignment.checkedInAt();
    checkedOutAt = assignment.checkedOutAt();
    endReason = assignment.endReason();
    cancelledAt = assignment.cancelledAt();
    cancellationKind = assignment.cancellationKind();
    updatedAt = now;
    updatedBy = actor;
  }

  public RoomAssignment toDomain() {
    return new RoomAssignment(
        id,
        roomId,
        studentAccountId,
        applicationId,
        previousAssignmentId,
        stayId,
        status,
        startDate,
        expectedEndDate,
        new ReservationInterval(effectiveStartAt, reservedUntil),
        checkedInAt,
        checkedOutAt,
        endReason,
        cancelledAt,
        cancellationKind);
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
