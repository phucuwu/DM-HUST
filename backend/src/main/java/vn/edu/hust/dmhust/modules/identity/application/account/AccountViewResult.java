package vn.edu.hust.dmhust.modules.identity.application.account;

import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;

/** The {@code Me} view. {@code roles} are sorted; {@code profileStatus} is null for Staff. */
// TRACE: US-S3-F19-003 AC-S3-F19-003-06
public record AccountViewResult(
    UUID accountId,
    String email,
    Classification classification,
    String fullName,
    List<String> roles,
    boolean mustChangePassword,
    String profileStatus) {

  /** Keeps its own unmodifiable copy of {@code roles} (S3-F19 RF-06). */
  public AccountViewResult {
    roles = List.copyOf(roles);
  }
}
