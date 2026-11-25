package vn.edu.hust.dmhust.modules.housing.domain;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Pure domain representation of an initial or scheduled room-to-type association ({@code
 * room_type_association}, ERD v1 §8).
 */
public record TypeAssociation(
    UUID id, UUID roomId, UUID roomTypeId, UUID capacityVersionId, LocalDate effectiveFrom) {

  public TypeAssociation {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(roomId, "roomId");
    Objects.requireNonNull(roomTypeId, "roomTypeId");
    Objects.requireNonNull(capacityVersionId, "capacityVersionId");
    Objects.requireNonNull(effectiveFrom, "effectiveFrom");
  }
}
