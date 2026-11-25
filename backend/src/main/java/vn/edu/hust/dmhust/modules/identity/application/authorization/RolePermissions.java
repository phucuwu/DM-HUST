package vn.edu.hust.dmhust.modules.identity.application.authorization;

import java.util.EnumSet;
import java.util.Set;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.identity.domain.OperationPermissions;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;

/** {@link Permissions} from the current request's roles and {@link OperationPermissions}. */
// TRACE: US-S1-F02-005 AC-S1-F02-005-01 AC-S1-F02-005-03
@Service
public class RolePermissions implements Permissions {

  private final IdentityQueries identity;

  public RolePermissions(IdentityQueries identity) {
    this.identity = identity;
  }

  @Override
  public boolean allows(Operation operation) {
    return identity
        .current()
        .map(account -> OperationPermissions.allows(domainRoles(account), operation))
        .orElse(false);
  }

  @Override
  public void require(Operation operation) {
    CurrentAccount account =
        identity
            .current()
            .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Not signed in"));
    if (!OperationPermissions.allows(domainRoles(account), operation)) {
      throw new AccessDeniedException("Operation " + operation + " is not granted");
    }
  }

  private static Set<RoleCode> domainRoles(CurrentAccount account) {
    Set<RoleCode> roles = EnumSet.noneOf(RoleCode.class);
    for (vn.edu.hust.dmhust.modules.identity.contract.RoleCode role : account.roles()) {
      roles.add(RoleCode.valueOf(role.name()));
    }
    return roles;
  }
}
