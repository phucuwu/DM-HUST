package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;

/** {@link IdentityQueries} answered from the request's security context (T030). */
// TRACE: US-S1-F02-005 AC-S1-F02-005-01
@Component
public class SecurityContextIdentityQueries implements IdentityQueries {

  @Override
  public Optional<CurrentAccount> current() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    return authentication instanceof DmsAuthentication dms
        ? Optional.of(dms.account())
        : Optional.empty();
  }
}
