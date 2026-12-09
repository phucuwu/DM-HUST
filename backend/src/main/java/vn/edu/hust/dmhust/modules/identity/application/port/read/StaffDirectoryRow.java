package vn.edu.hust.dmhust.modules.identity.application.port.read;

import java.util.List;
import java.util.UUID;

/** One Staff account of the directory (AC-S2-F12-007-01). */
public record StaffDirectoryRow(
    UUID id, String fullName, String email, boolean active, List<String> roles) {

  public StaffDirectoryRow {
    roles = List.copyOf(roles);
  }
}
