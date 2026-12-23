package vn.edu.hust.dmhust.modules.notification.application.failure;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.notification.application.port.read.FailureRow;
import vn.edu.hust.dmhust.modules.notification.contract.AccommodationAuditScope;
import vn.edu.hust.dmhust.modules.notification.domain.OwningTeam;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * Who may see and retry a failure-queue entry (S2-F17 T126, T127; http-api §4). FINANCE entries
 * need {@code FINANCE_NOTICE_FAILURE_MANAGE}. ACCOMMODATION entries need {@code
 * ACCOMMODATION_NOTICE_FAILURE_MANAGE} and the source process's scope check of the notice's record
 * (proposal P-06); with no scope check for that source, no entry is in scope.
 */
@Component
public class NoticeFailureAccess {

  private final Permissions permissions;
  private final IdentityQueries identity;
  private final Map<String, AccommodationAuditScope> scopes;

  public NoticeFailureAccess(
      Permissions permissions, IdentityQueries identity, List<AccommodationAuditScope> scopes) {
    this.permissions = permissions;
    this.identity = identity;
    this.scopes =
        scopes.stream()
            .collect(Collectors.toUnmodifiableMap(AccommodationAuditScope::domain, scope -> scope));
  }

  /** The {@code team} parameter; anything but FINANCE or ACCOMMODATION is 400. */
  OwningTeam team(String raw) {
    String value = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
    for (OwningTeam team : OwningTeam.values()) {
      if (team.name().equals(value)) {
        return team;
      }
    }
    throw DomainException.validation(
        List.of(
            new ValidationError("team", "INVALID_VALUE", "team must be FINANCE or ACCOMMODATION")));
  }

  /** 403 unless the caller may manage {@code team}'s queue. */
  // TRACE: US-S2-F17-005 AC-S2-F17-005-03
  void require(OwningTeam team) {
    permissions.require(operation(team));
  }

  /** 403 unless the caller may manage at least one queue. */
  void requireAny() {
    if (!permissions.allows(operation(OwningTeam.FINANCE))) {
      permissions.require(operation(OwningTeam.ACCOMMODATION));
    }
  }

  /** Whether the caller may see and retry {@code row}: its team's operation, then its scope. */
  // TRACE: US-S2-F17-005 AC-S2-F17-005-03
  boolean mayHandle(FailureRow row) {
    if (!permissions.allows(operation(row.team()))) {
      return false;
    }
    return row.team() == OwningTeam.FINANCE || inScope(row);
  }

  /** The accommodation scope check of the notice's source; no check means not in scope. */
  boolean inScope(FailureRow row) {
    AccommodationAuditScope scope = scopes.get(row.source().name());
    if (scope == null) {
      return false;
    }
    UUID staff = identity.current().orElseThrow(DomainException::notFound).accountId();
    return scope.recordInScope(staff, row.recordType(), row.recordRef());
  }

  private static Operation operation(OwningTeam team) {
    return switch (team) {
      case FINANCE -> Operation.FINANCE_NOTICE_FAILURE_MANAGE;
      case ACCOMMODATION -> Operation.ACCOMMODATION_NOTICE_FAILURE_MANAGE;
    };
  }
}
