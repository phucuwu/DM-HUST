package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.springframework.data.domain.Persistable;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyEvent;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomAssignment;

/**
 * An appended row of the outcome feed {@code assignment_outcome} (changeset
 * accommodation-014-assignment-outcome). The stay, cancellation and correction columns are mapped
 * with the slices that write them.
 */
@Entity
@Immutable
@Table(name = "assignment_outcome")
public class AssignmentOutcomeEntity implements Persistable<Long> {

  @Id private long sequence;

  @Column(name = "event_id", nullable = false)
  private UUID eventId;

  @Enumerated(EnumType.STRING)
  @Column(name = "outcome_type", nullable = false, length = 30)
  private ResidencyEvent.Type type;

  @Column(name = "assignment_id", nullable = false)
  private UUID assignmentId;

  @Column(name = "student_account_id", nullable = false)
  private UUID studentAccountId;

  @Column(name = "room_id", nullable = false)
  private UUID roomId;

  @Column(name = "effective_at", nullable = false)
  private Instant effectiveAt;

  @Column(name = "recorded_at", nullable = false)
  private Instant recordedAt;

  protected AssignmentOutcomeEntity() {}

  public AssignmentOutcomeEntity(long sequence, ResidencyEvent event, RoomAssignment assignment) {
    this.sequence = sequence;
    eventId = event.id();
    type = event.type();
    assignmentId = assignment.id();
    studentAccountId = assignment.studentAccountId();
    roomId = assignment.roomId();
    effectiveAt = event.effectiveAt();
    recordedAt = event.recordedAt();
  }

  @Override
  public Long getId() {
    return sequence;
  }

  /** Rows are only ever inserted, so saving one never reads or merges. */
  @Override
  public boolean isNew() {
    return true;
  }
}
