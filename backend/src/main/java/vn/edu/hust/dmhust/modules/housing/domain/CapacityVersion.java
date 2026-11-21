package vn.edu.hust.dmhust.modules.housing.domain;

import java.util.Objects;
import java.util.UUID;

/** One immutable capacity version of a room type (BR-RT-11, BR-RT-18, BR-RT-19). */
public record CapacityVersion(UUID id, UUID roomTypeId, int versionNumber, int bedCapacity) {

  public CapacityVersion {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(roomTypeId, "roomTypeId");
    if (versionNumber <= 0 || bedCapacity <= 0) {
      throw new IllegalArgumentException("version number and bed capacity must be positive");
    }
  }
}
