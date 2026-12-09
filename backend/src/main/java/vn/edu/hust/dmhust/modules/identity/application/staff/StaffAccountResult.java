package vn.edu.hust.dmhust.modules.identity.application.staff;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A Staff account after creation or a role change (S2-F12 slice S6). {@code temporaryPassword} and
 * {@code expiresAt} are set only on creation, shown once; {@code changed} is false for an unchanged
 * role set (AC-S2-F12-002-05).
 */
public record StaffAccountResult(
    UUID accountId,
    String fullName,
    String email,
    List<String> roles,
    boolean active,
    boolean changed,
    String temporaryPassword,
    Instant expiresAt) {

  public StaffAccountResult {
    roles = List.copyOf(roles);
  }
}
