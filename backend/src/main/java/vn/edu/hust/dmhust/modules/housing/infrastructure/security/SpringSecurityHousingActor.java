package vn.edu.hust.dmhust.modules.housing.infrastructure.security;

import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.housing.application.HousingActor;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;

/**
 * The {@link HousingActor} of a request, read through identity's published {@link IdentityQueries}
 * contract (research R2).
 */
@Component
public class SpringSecurityHousingActor implements HousingActor {

  static final String HOUSING_MANAGER = "HOUSING_MANAGER";

  private final IdentityQueries identity;

  public SpringSecurityHousingActor(IdentityQueries identity) {
    this.identity = identity;
  }

  // TRACE: US-S1-F04-006 AC-S1-F04-006-07
  @Override
  public UUID requireHousingManager() {
    CurrentAccount account =
        identity.current().orElseThrow(() -> new AccessDeniedException("Not signed in"));
    if (!account.hasRole(HOUSING_MANAGER)) {
      throw new AccessDeniedException("Housing Manager role required");
    }
    if (account.accountId() == null) {
      throw new AccessDeniedException("The caller is not a DMS account");
    }
    return account.accountId();
  }
}
