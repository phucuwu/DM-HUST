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
import org.hibernate.annotations.Immutable;
import vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentStatus;

/**
 * A row of {@code room_assignment} (changeset accommodation-001-room-assignment). Read only in
 * Sprint 1: the mapping is {@link Immutable}, has no setters and no public constructor, and no use
 * case writes the table (Constitution IV exception, FND-33).
 */
@Entity
@Immutable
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

  public UUID getId() {
    return id;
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
