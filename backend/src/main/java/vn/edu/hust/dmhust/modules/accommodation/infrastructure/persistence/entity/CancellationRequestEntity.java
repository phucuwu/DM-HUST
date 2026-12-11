package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequest;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequestStatus;

/** A row of {@code cancellation_request} (changesets accommodation-002 and accommodation-003). */
@Entity
@Table(name = "cancellation_request")
public class CancellationRequestEntity {

  @Id private UUID id;

  @Column(name = "assignment_id", nullable = false, updatable = false)
  private UUID assignmentId;

  @Column(name = "reason", nullable = false, length = 1000, updatable = false)
  private String reason;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 10)
  private CancellationRequestStatus status;

  @Column(name = "submitted_at", nullable = false, updatable = false)
  private Instant submittedAt;

  @Column(name = "withdrawn_at")
  private Instant withdrawnAt;

  @Column(name = "decided_at")
  private Instant decidedAt;

  @Column(name = "decided_by")
  private UUID decidedBy;

  @Column(name = "decision_reason", length = 1000)
  private String decisionReason;

  protected CancellationRequestEntity() {}

  public static CancellationRequestEntity created(CancellationRequest request) {
    CancellationRequestEntity entity = new CancellationRequestEntity();
    entity.id = request.id();
    entity.assignmentId = request.assignmentId();
    entity.reason = request.reason();
    entity.submittedAt = request.submittedAt();
    entity.apply(request);
    return entity;
  }

  /** Copies the mutable state of {@code request}, whose identity must match this row. */
  public void apply(CancellationRequest request) {
    if (!id.equals(request.id())) {
      throw new IllegalArgumentException("request id does not match the row");
    }
    status = request.status();
    withdrawnAt = request.withdrawnAt();
    decidedAt = request.decidedAt();
    decidedBy = request.decidedBy();
    decisionReason = request.decisionReason();
  }

  public CancellationRequest toDomain() {
    return new CancellationRequest(
        id,
        assignmentId,
        reason,
        status,
        submittedAt,
        withdrawnAt,
        decidedAt,
        decidedBy,
        decisionReason);
  }

  public UUID getId() {
    return id;
  }
}
