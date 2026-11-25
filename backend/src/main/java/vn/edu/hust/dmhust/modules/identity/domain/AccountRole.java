package vn.edu.hust.dmhust.modules.identity.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Framework-free domain state of a role held by an account ({@code account_role}). */
public record AccountRole(
    UUID accountId,
    RoleCode roleCode,
    Classification classification,
    Instant assignedAt,
    UUID assignedBy) {

  public AccountRole {
    Objects.requireNonNull(accountId);
    Objects.requireNonNull(roleCode);
    Objects.requireNonNull(classification);
    Objects.requireNonNull(assignedAt);
  }

  public static AccountRole assign(
      UUID accountId, RoleCode roleCode, Instant assignedAt, UUID assignedBy) {
    return new AccountRole(accountId, roleCode, roleCode.classification(), assignedAt, assignedBy);
  }
}
