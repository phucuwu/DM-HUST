package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.springframework.data.domain.Persistable;
import vn.edu.hust.dmhust.modules.accommodation.domain.AllocationSkip;
import vn.edu.hust.dmhust.modules.accommodation.domain.SkipReason;

/** An appended row of {@code allocation_skip} (changeset accommodation-013-allocation-skip). */
@Entity
@Immutable
@Table(name = "allocation_skip")
public class AllocationSkipEntity implements Persistable<UUID> {

  @Id private UUID id;

  @Column(name = "allocated_assignment_id", nullable = false)
  private UUID allocatedAssignmentId;

  @Column(name = "skipped_application_id", nullable = false)
  private UUID skippedApplicationId;

  @Column(name = "queue_position", nullable = false)
  private int queuePosition;

  @Enumerated(EnumType.STRING)
  @Column(name = "reason_code", nullable = false, length = 30)
  private SkipReason reason;

  protected AllocationSkipEntity() {}

  public AllocationSkipEntity(UUID id, UUID allocatedAssignmentId, AllocationSkip skip) {
    this.id = id;
    this.allocatedAssignmentId = allocatedAssignmentId;
    this.skippedApplicationId = skip.applicationId();
    this.queuePosition = skip.queuePosition();
    this.reason = skip.reason();
  }

  @Override
  public UUID getId() {
    return id;
  }

  /** Rows are only ever inserted, so saving one never reads or merges. */
  @Override
  public boolean isNew() {
    return true;
  }
}
