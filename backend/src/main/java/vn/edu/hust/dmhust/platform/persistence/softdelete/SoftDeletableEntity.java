package vn.edu.hust.dmhust.platform.persistence.softdelete;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Base class of an entity with an approved delete operation (DEC §4.8; today only BUILDING, BQ-17).
 * A delete is {@link #markDeleted}; there is no undelete and no hard delete.
 *
 * <p>Each subclass must also carry {@code @Filter(name = "softDelete")}: whether Hibernate inherits
 * it from a mapped superclass is UNVERIFIED (design gate, condition b), so the annotation is
 * explicit and an architecture rule checks it.
 */
// TRACE: US-S1-F01-004 AC-S1-F01-004-01 AC-S1-F01-004-03
@MappedSuperclass
public abstract class SoftDeletableEntity {

  /** The name of the Hibernate filter every subclass carries. */
  public static final String FILTER = "softDelete";

  @Column(name = "is_deleted", nullable = false)
  private boolean deleted;

  @Column(name = "deleted_at")
  private Instant deletedAt;

  @Column(name = "deleted_by")
  private UUID deletedBy;

  // TRACE: US-S1-F01-004 AC-S1-F01-004-01
  /**
   * Marks this row deleted, once.
   *
   * @throws IllegalStateException if it is already deleted, so the first deletion record is kept
   */
  public void markDeleted(UUID actorId, Instant at) {
    if (deleted) {
      throw new IllegalStateException("Already deleted");
    }
    this.deleted = true;
    this.deletedAt = Objects.requireNonNull(at, "at");
    this.deletedBy = actorId;
  }

  public boolean isDeleted() {
    return deleted;
  }

  public Instant getDeletedAt() {
    return deletedAt;
  }

  public UUID getDeletedBy() {
    return deletedBy;
  }
}
