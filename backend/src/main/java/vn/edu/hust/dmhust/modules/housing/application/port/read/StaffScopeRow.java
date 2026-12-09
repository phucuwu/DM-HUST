package vn.edu.hust.dmhust.modules.housing.application.port.read;

import java.util.Set;
import java.util.UUID;

/** An account's open building assignments and its scope revision (C-03). */
public record StaffScopeRow(Set<UUID> buildings, long revision) {

  public StaffScopeRow {
    buildings = Set.copyOf(buildings);
  }
}
