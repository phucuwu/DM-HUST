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
import vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentOutcome;
import vn.edu.hust.dmhust.modules.accommodation.domain.OutcomeType;

/**
 * An appended row of the outcome feed {@code assignment_outcome} (changeset
 * accommodation-014-assignment-outcome).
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
  private OutcomeType type;

  @Column(name = "assignment_id", nullable = false)
  private UUID assignmentId;

  @Column(name = "student_account_id", nullable = false)
  private UUID studentAccountId;

  @Column(name = "room_id", nullable = false)
  private UUID roomId;

  @Column(name = "stay_id")
  private UUID stayId;

  @Column(name = "stay_revision")
  private Long stayRevision;

  @Column(name = "cancellation_request_id")
  private UUID cancellationRequestId;

  @Enumerated(EnumType.STRING)
  @Column(name = "decision", length = 10)
  private AssignmentOutcome.Decision decision;

  @Column(name = "corrects_event_id")
  private UUID correctsEventId;

  @Column(name = "effective_at", nullable = false)
  private Instant effectiveAt;

  @Column(name = "recorded_at", nullable = false)
  private Instant recordedAt;

  protected AssignmentOutcomeEntity() {}

  public AssignmentOutcomeEntity(long sequence, AssignmentOutcome outcome) {
    this.sequence = sequence;
    eventId = outcome.eventId();
    type = outcome.type();
    assignmentId = outcome.assignmentId();
    studentAccountId = outcome.studentAccountId();
    roomId = outcome.roomId();
    stayId = outcome.stayId();
    stayRevision = outcome.stayRevision();
    cancellationRequestId = outcome.cancellationRequestId();
    decision = outcome.decision();
    correctsEventId = outcome.correctsEventId();
    effectiveAt = outcome.effectiveAt();
    recordedAt = outcome.recordedAt();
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
