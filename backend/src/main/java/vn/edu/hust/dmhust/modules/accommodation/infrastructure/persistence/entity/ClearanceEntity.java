package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import vn.edu.hust.dmhust.modules.accommodation.domain.Clearance;
import vn.edu.hust.dmhust.modules.accommodation.domain.ClearanceBlock;
import vn.edu.hust.dmhust.modules.accommodation.domain.ClearanceEvaluation;

/**
 * A row of {@code clearance} (changesets accommodation-016 and accommodation-018). The columns
 * {@code finance_reference_id} and {@code finance_revision} are unused and not mapped.
 */
@Entity
@Table(name = "clearance")
public class ClearanceEntity {

  @Id private UUID id;

  @Column(name = "stay_id", nullable = false, updatable = false)
  private UUID stayId;

  @Column(name = "departure_event_id", nullable = false, updatable = false)
  private UUID departureEventId;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 10)
  private Clearance.Status status;

  @Column(name = "opened_at", nullable = false, updatable = false)
  private Instant openedAt;

  @Column(name = "evaluated_at")
  private Instant evaluatedAt;

  @Column(name = "finance_reference_at")
  private Instant financeReferenceAt;

  @Column(name = "finance_ledger_revision")
  private Long financeLedgerRevision;

  @Column(name = "finance_student_revision")
  private Long financeStudentRevision;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "blocking_categories")
  private List<String> blockingCategories;

  @Column(name = "finalized_at")
  private Instant finalizedAt;

  @Column(name = "voided_at")
  private Instant voidedAt;

  @Column(name = "void_reason", length = 1000)
  private String voidReason;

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

  protected ClearanceEntity() {}

  public static ClearanceEntity created(Clearance clearance, UUID actor, Instant now) {
    ClearanceEntity entity = new ClearanceEntity();
    entity.id = clearance.id();
    entity.stayId = clearance.stayId();
    entity.departureEventId = clearance.departureEventId();
    entity.openedAt = clearance.openedAt();
    entity.createdAt = now;
    entity.createdBy = actor;
    entity.apply(clearance, actor, now);
    return entity;
  }

  /** Copies the mutable state of {@code clearance}, whose identity must match this row. */
  public void apply(Clearance clearance, UUID actor, Instant now) {
    if (!id.equals(clearance.id())) {
      throw new IllegalArgumentException("clearance id does not match the row");
    }
    status = clearance.status();
    ClearanceEvaluation evaluation = clearance.evaluation();
    if (evaluation != null) {
      evaluatedAt = evaluation.evaluatedAt();
      financeReferenceAt = evaluation.referenceAt();
      financeLedgerRevision = evaluation.ledgerRevision();
      financeStudentRevision = evaluation.studentRevision();
      blockingCategories = evaluation.blocks().stream().map(Enum::name).toList();
    }
    finalizedAt = clearance.finalizedAt();
    voidedAt = clearance.voidedAt();
    voidReason = clearance.voidReason();
    updatedAt = now;
    updatedBy = actor;
  }

  public Clearance toDomain() {
    ClearanceEvaluation evaluation =
        evaluatedAt == null
            ? null
            : new ClearanceEvaluation(
                evaluatedAt,
                financeReferenceAt,
                financeLedgerRevision,
                financeStudentRevision,
                blockingCategories.stream().map(ClearanceBlock::valueOf).toList());
    return new Clearance(
        id,
        stayId,
        departureEventId,
        status,
        openedAt,
        evaluation,
        finalizedAt,
        voidedAt,
        voidReason);
  }

  public UUID getId() {
    return id;
  }
}
