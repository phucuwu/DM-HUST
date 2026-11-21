package vn.edu.hust.dmhust.platform.security;

import java.util.List;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;

/**
 * How a business module extends the one platform security chain without the platform depending on
 * it (Constitution IV; S1-F02 T029). A module may:
 *
 * <ul>
 *   <li>name exact {@code /api} endpoints that need no authentication, such as sign-in;
 *   <li>add its own filters, such as session authentication.
 * </ul>
 *
 * It cannot weaken the rest: an opened endpoint must be one method on one concrete path under
 * {@code /api/}, CSRF still applies to it, and every other request keeps the S1-F01 rules.
 */
// TRACE: US-S1-F01-008 AC-S1-F01-008-06
public interface PlatformSecurityContribution {

  /** One method on one concrete path, for example {@code POST /api/auth/login}. */
  record PublicEndpoint(HttpMethod method, String path) {}

  default List<PublicEndpoint> publicEndpoints() {
    return List.of();
  }

  /** Adds the module's filters to the chain. Runs before the authorization rules are applied. */
  default void addFilters(HttpSecurity http) throws Exception {}
}
