package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import vn.edu.hust.dmhust.modules.accommodation.domain.ClearanceBlock;
import vn.edu.hust.dmhust.modules.accommodation.domain.ClearanceReviewItem;

/** A row of {@code clearance_review_item} (changeset accommodation-019-clearance-review-item). */
@Entity
@Table(name = "clearance_review_item")
public class ClearanceReviewItemEntity {

  @Id private UUID id;

  @Column(name = "clearance_id", nullable = false, updatable = false)
  private UUID clearanceId;

  @Column(name = "raised_at", nullable = false, updatable = false)
  private Instant raisedAt;

  @Column(name = "finance_event_id", nullable = false, updatable = false)
  private UUID financeEventId;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "blocking_categories", nullable = false, updatable = false)
  private List<String> blockingCategories;

  @Column(name = "resolved_at")
  private Instant resolvedAt;

  @Column(name = "resolved_by")
  private UUID resolvedBy;

  @Column(name = "resolution_note", length = 1000)
  private String resolutionNote;

  @Version
  @Column(name = "version", nullable = false)
  private long version;

  protected ClearanceReviewItemEntity() {}

  public static ClearanceReviewItemEntity created(ClearanceReviewItem item) {
    ClearanceReviewItemEntity entity = new ClearanceReviewItemEntity();
    entity.id = item.id();
    entity.clearanceId = item.clearanceId();
    entity.raisedAt = item.raisedAt();
    entity.financeEventId = item.financeEventId();
    entity.blockingCategories = item.blocks().stream().map(Enum::name).toList();
    entity.apply(item);
    return entity;
  }

  /** Copies the resolution of {@code item}, whose identity must match this row. */
  public void apply(ClearanceReviewItem item) {
    if (!id.equals(item.id())) {
      throw new IllegalArgumentException("review item id does not match the row");
    }
    resolvedAt = item.resolvedAt();
    resolvedBy = item.resolvedBy();
    resolutionNote = item.note();
  }

  public ClearanceReviewItem toDomain() {
    return new ClearanceReviewItem(
        id,
        clearanceId,
        raisedAt,
        financeEventId,
        blockingCategories.stream().map(ClearanceBlock::valueOf).toList(),
        resolvedAt,
        resolvedBy,
        resolutionNote);
  }

  public UUID getId() {
    return id;
  }
}
