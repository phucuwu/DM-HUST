package vn.edu.hust.archfixture.modules.identity.infrastructure;

import org.springframework.security.core.context.SecurityContextHolder;

/** Allowed: the {@code identity} module owns {@link SecurityContextHolder} access. */
public class IdentityUsesSecurityContextHolder {
  public Object currentAuthentication() {
    return SecurityContextHolder.getContext().getAuthentication();
  }
}
