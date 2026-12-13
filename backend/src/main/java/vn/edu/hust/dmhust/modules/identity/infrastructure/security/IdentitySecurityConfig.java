package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import java.time.Clock;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.csrf.CsrfFilter;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.identity.api.port.AuthCookieDelivery;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.application.session.ReadSessionHandler;
import vn.edu.hust.dmhust.modules.identity.contract.StudentAccessGate;
import vn.edu.hust.dmhust.platform.security.PlatformSecurityContribution;

/**
 * Identity's part of the one security chain (research SD-03 to SD-05; T029). It extends the S1-F01
 * baseline and never weakens it:
 *
 * <ul>
 *   <li>four named public endpoints: CSRF token, registration, sign-in and refresh. CSRF still
 *       applies to the three unsafe ones (login CSRF);
 *   <li>filters after CSRF, in this order: session authentication, the forced password change, then
 *       the pre-approval gate;
 *   <li>CORS stays the platform allowlist from {@code DMS_CORS_ALLOWED_ORIGINS}.
 * </ul>
 *
 * Only a web application has these beans; startup fails without {@code DMS_JWT_SIGNING_KEY}.
 */
// TRACE: US-S1-F02-003 AC-S1-F02-003-07 AC-S1-F02-003-08
@Configuration(proxyBeanMethods = false)
@Import(AuthCookies.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class IdentitySecurityConfig {

  static final List<PlatformSecurityContribution.PublicEndpoint> PUBLIC =
      List.of(
          new PlatformSecurityContribution.PublicEndpoint(HttpMethod.GET, "/api/auth/csrf"),
          new PlatformSecurityContribution.PublicEndpoint(HttpMethod.POST, "/api/auth/register"),
          new PlatformSecurityContribution.PublicEndpoint(HttpMethod.POST, "/api/auth/login"),
          new PlatformSecurityContribution.PublicEndpoint(HttpMethod.POST, "/api/auth/refresh"),
          // S2-F12 slice S5: public account recovery (N-4 to N-7)
          new PlatformSecurityContribution.PublicEndpoint(
              HttpMethod.POST, "/api/auth/temporary-password/replacement-requests"),
          new PlatformSecurityContribution.PublicEndpoint(
              HttpMethod.POST, "/api/auth/temporary-password/confirmations"),
          new PlatformSecurityContribution.PublicEndpoint(
              HttpMethod.POST, "/api/auth/password-reset-requests"),
          new PlatformSecurityContribution.PublicEndpoint(
              HttpMethod.POST, "/api/auth/password-resets"),
          // S2-F12 slice S10: Google sign-in and Google's redirect back (N-8, N-9)
          new PlatformSecurityContribution.PublicEndpoint(
              HttpMethod.POST, "/api/auth/google/sign-in-requests"),
          new PlatformSecurityContribution.PublicEndpoint(
              HttpMethod.GET, "/api/auth/google/callback"));

  @Bean
  // TRACE: US-S1-F02-003 AC-S1-F02-003-07 AC-S1-F02-003-08
  DmsJwtCodec dmsJwtCodec(
      @Value("${DMS_JWT_SIGNING_KEY:}") String signingKey,
      @Value("${DMS_JWT_PREVIOUS_SIGNING_KEY:}") String previousKey,
      Clock clock) {
    return new DmsJwtCodec(signingKey, previousKey, clock);
  }

  @Bean
  AuthCookieDelivery authCookieDelivery(DmsJwtCodec codec, AuthCookies cookies) {
    return new CookieAuthDelivery(codec, cookies);
  }

  @Bean
  PlatformSecurityContribution identitySecurityContribution(
      DmsJwtCodec codec,
      ManageSessionHandler manageSessions,
      ReadSessionHandler readSessions,
      ObjectProvider<StudentAccessGate> gate,
      ObjectMapper mapper) {
    return new PlatformSecurityContribution() {
      @Override
      public List<PublicEndpoint> publicEndpoints() {
        return PUBLIC;
      }

      @Override
      public void addFilters(HttpSecurity http) {
        http.addFilterAfter(
            new SessionAuthenticationFilter(codec, manageSessions, readSessions, mapper),
            CsrfFilter.class);
        Set<String> publicOperations =
            PUBLIC.stream()
                .map(e -> e.method().name() + " " + e.path())
                .collect(Collectors.toUnmodifiableSet());
        http.addFilterAfter(
            new ForcedPasswordChangeFilter(mapper, publicOperations),
            SessionAuthenticationFilter.class);
        http.addFilterAfter(
            new PreApprovalAllowlistFilter(gate.getIfAvailable(), mapper, publicOperations),
            ForcedPasswordChangeFilter.class);
      }
    };
  }
}
