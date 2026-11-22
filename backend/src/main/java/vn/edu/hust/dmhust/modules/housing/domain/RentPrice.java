package vn.edu.hust.dmhust.modules.housing.domain;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * One immutable, effective-dated monthly rent of a room type, in whole VND (BR-RT-02, BR-RT-07).
 */
public record RentPrice(UUID id, UUID roomTypeId, long monthlyRent, LocalDate effectiveFrom) {

  public RentPrice {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(roomTypeId, "roomTypeId");
    Objects.requireNonNull(effectiveFrom, "effectiveFrom");
    if (monthlyRent <= 0) {
      throw new IllegalArgumentException("monthly rent must be positive");
    }
  }
}
