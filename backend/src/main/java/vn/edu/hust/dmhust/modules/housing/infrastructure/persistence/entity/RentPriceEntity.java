package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import vn.edu.hust.dmhust.modules.housing.domain.RentPrice;

/** An immutable row of {@code room_type_rent_price} (BR-RT-02, BR-RT-07). */
@Entity
@Immutable
@Table(name = "room_type_rent_price")
public class RentPriceEntity {

  @Id private UUID id;

  @Column(name = "room_type_id", nullable = false, updatable = false)
  private UUID roomTypeId;

  @Column(name = "monthly_rent", nullable = false, updatable = false)
  private long monthlyRent;

  @Column(name = "effective_from", nullable = false, updatable = false)
  private LocalDate effectiveFrom;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "created_by", updatable = false)
  private UUID createdBy;

  protected RentPriceEntity() {}

  public RentPriceEntity(RentPrice rent, UUID actor, Instant now) {
    this.id = rent.id();
    this.roomTypeId = rent.roomTypeId();
    this.monthlyRent = rent.monthlyRent();
    this.effectiveFrom = rent.effectiveFrom();
    this.createdAt = now;
    this.createdBy = actor;
  }

  public UUID getId() {
    return id;
  }
}
