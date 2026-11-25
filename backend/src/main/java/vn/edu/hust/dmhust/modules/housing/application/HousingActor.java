package vn.edu.hust.dmhust.modules.housing.application;

import java.util.UUID;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * Who is calling a housing use case (research R2). Every housing mutation starts with {@link
 * #require(Operation)}, delegating role checks to identity's {@link Permissions} and resolving the
 * caller's account id through {@link IdentityQueries}.
 */
@Component
public class HousingActor {

  private final Permissions permissions;
  private final IdentityQueries identity;

  public HousingActor(Permissions permissions, IdentityQueries identity) {
    this.permissions = permissions;
    this.identity = identity;
  }

  // TRACE: US-S1-F04-006 AC-S1-F04-006-07
  public UUID require(Operation operation) {
    permissions.require(operation);
    CurrentAccount account =
        identity
            .current()
            .orElseThrow(() ->
                DomainException.unauthenticated("AUTH_REQUIRED", "Authentication is required."));
    if (account.accountId() == null) {
      throw DomainException.forbidden("FORBIDDEN", "The caller is not a DMS account.");
    }
    return account.accountId();
  }
}
