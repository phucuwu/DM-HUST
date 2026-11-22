package vn.edu.hust.dmhust.modules.occupancy.application;

import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.identity.api.*;

@Service
public class DashboardAccess {
  private final Permissions permissions;
  private final IdentityQueries identity;

  public DashboardAccess(Permissions permissions, IdentityQueries identity) {
    this.permissions = permissions;
    this.identity = identity;
  }

  public record Scope(UUID accountId, boolean campus) {}

  // TRACE: US-S1-F05-001 AC-S1-F05-001-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S1-F05-002 AC-S1-F05-002-05 BR-AUTH-04 BR-AUTH-49
  public Scope current() {
    return current(Operation.OCCUPANCY_DASHBOARD_READ);
  }

  Scope current(Operation operation) {
    permissions.require(operation);
    CurrentAccount account =
        identity
            .current()
            .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Sign in required"));
    boolean campus = account.hasRole("HOUSING_MANAGER");
    if (!campus && !account.hasRole("ACCOMMODATION_STAFF"))
      throw new AccessDeniedException("Dashboard scope required");
    return new Scope(account.accountId(), campus);
  }
}
