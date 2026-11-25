package vn.edu.hust.dmhust.modules.identity.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Pure domain representation of a role held by an account ({@code account_role}). */
// TRACE: US-S1-F02-006 AC-S1-F02-006-01 AC-S1-F02-006-02
public record AccountRole(
    UUID accountId,
    RoleCode roleCode,
    Classification classification,
    Instant assignedAt,
    UUID assignedBy) {

  public AccountRole {
    Objects.requireNonNull(accountId, "accountId");
    Objects.requireNonNull(roleCode, "roleCode");
    Objects.requireNonNull(classification, "classification");
    Objects.requireNonNull(assignedAt, "assignedAt");
  }

  public AccountRole(UUID accountId, RoleCode roleCode, Instant assignedAt, UUID assignedBy) {
    this(accountId, roleCode, roleCode.classification(), assignedAt, assignedBy);
  }
}
