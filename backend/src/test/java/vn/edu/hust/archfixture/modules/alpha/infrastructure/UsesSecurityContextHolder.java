package vn.edu.hust.archfixture.modules.alpha.infrastructure;

import org.springframework.security.core.context.SecurityContextHolder;

/** VIOLATION (issue #15): non-identity module reads {@link SecurityContextHolder} directly. */
public class UsesSecurityContextHolder {
  public Object currentAuthentication() {
    return SecurityContextHolder.getContext().getAuthentication();
  }
}
