package vn.edu.hust.dmhust.modules.accommodation.application.authorization;

import java.util.UUID;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.platform.error.DomainException;

/** The staff member calling an accommodation use case, as {@code HousingActor} does for housing. */
@Component
public class AccommodationActor {

  private final Permissions permissions;
  private final IdentityQueries identity;

  public AccommodationActor(Permissions permissions, IdentityQueries identity) {
    this.permissions = permissions;
    this.identity = identity;
  }

  /** The caller's account id, once their roles allow {@code operation}. */
  // TRACE: US-S2-F14-009 AC-S2-F14-009-01 BR-AUTH-04 BR-AUTH-49
  public UUID require(Operation operation) {
    permissions.require(operation);
    return identity
        .current()
        .map(CurrentAccount::accountId)
        .orElseThrow(
            () -> DomainException.unauthenticated("AUTH_REQUIRED", "Authentication is required."));
  }
}
