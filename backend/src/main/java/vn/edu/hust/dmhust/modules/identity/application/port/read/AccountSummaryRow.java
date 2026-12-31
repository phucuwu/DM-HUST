package vn.edu.hust.dmhust.modules.identity.application.port.read;

import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;

/** Non-secret account columns and sorted role codes for {@code Me} views. */
public record AccountSummaryRow(
    UUID id,
    String loginEmail,
    Classification classification,
    String fullName,
    boolean mustChangePassword,
    List<String> roleCodes) {

  public AccountSummaryRow {
    roleCodes = List.copyOf(roleCodes);
  }
}
