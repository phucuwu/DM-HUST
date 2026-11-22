package vn.edu.hust.dmhust.modules.housing.infrastructure.security;

import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.housing.application.HousingActor;

/**
 * The {@link HousingActor} of a request, read from the Spring Security context (research R2).
 *
 * <p><b>Contract with S1-F02 (DEP-1, agreed 2026-11-21, 08-approval-record A-3).</b> On every
 * authenticated request, the authentication carries the account's DMS roles as {@code ROLE_<role
 * code>} authorities, read from DMS records, and its name is the account id (a UUID). S1-F02's
 * {@code DmsAuthentication} does both; {@code HousingAuthenticationContractIT} proves it through
 * the real sign-in.
 */
@Component
public class SpringSecurityHousingActor implements HousingActor {

  static final String HOUSING_MANAGER = "ROLE_HOUSING_MANAGER";

  private static final AuthenticationTrustResolver TRUST = new AuthenticationTrustResolverImpl();

  // TRACE: US-S1-F04-006 AC-S1-F04-006-07
  @Override
  public UUID requireHousingManager() {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null || !auth.isAuthenticated() || TRUST.isAnonymous(auth)) {
      throw new AccessDeniedException("Not signed in");
    }
    boolean manager =
        auth.getAuthorities().stream()
            .map(GrantedAuthority::getAuthority)
            .anyMatch(HOUSING_MANAGER::equals);
    if (!manager) {
      throw new AccessDeniedException("Housing Manager role required");
    }
    try {
      return UUID.fromString(auth.getName());
    } catch (IllegalArgumentException notAnAccount) {
      throw new AccessDeniedException("The caller is not a DMS account");
    }
  }
}
