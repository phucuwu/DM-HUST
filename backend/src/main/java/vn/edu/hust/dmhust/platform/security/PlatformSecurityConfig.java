package vn.edu.hust.dmhust.platform.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.DispatcherType;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.savedrequest.NullRequestCache;

/**
 * The one security filter chain (research R4). Deny by default: only the health probes, and the
 * documentation where {@code dms.docs.public=true}, are public; every {@code /api/**} route needs
 * authentication, which S1-F02 provides. No form login, HTTP Basic, logout page or default user.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@Import(CorsPolicyConfiguration.class)
public class PlatformSecurityConfig {

  static final String[] PROBES = {"/actuator/health/readiness", "/actuator/health/liveness"};
  static final String[] DOCS = {
    "/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**"
  };

  // TRACE: US-S1-F01-008 AC-S1-F01-008-01 AC-S1-F01-008-02 AC-S1-F01-008-03 AC-S1-F01-008-04
  // TRACE: US-S1-F01-008 AC-S1-F01-008-05 AC-S1-F01-008-06
  // TRACE: US-S1-F01-003 AC-S1-F01-003-05
  @Bean
  SecurityFilterChain platformSecurityFilterChain(
      HttpSecurity http,
      ObjectMapper mapper,
      @Value("${dms.docs.public:false}") boolean docsPublic,
      @Value("${dms.cookie.secure:true}") boolean secureCookies,
      ObjectProvider<PlatformSecurityContribution> contributions)
      throws Exception {
    List<PlatformSecurityContribution> modules = contributions.orderedStream().toList();
    List<PlatformSecurityContribution.PublicEndpoint> publicEndpoints = new ArrayList<>();
    for (PlatformSecurityContribution module : modules) {
      for (PlatformSecurityContribution.PublicEndpoint endpoint : module.publicEndpoints()) {
        publicEndpoints.add(checked(endpoint));
      }
      module.addFilters(http);
    }

    CookieCsrfTokenRepository csrfTokens = CookieCsrfTokenRepository.withHttpOnlyFalse();
    csrfTokens.setCookieCustomizer(cookie -> cookie.secure(secureCookies));

    http.authorizeHttpRequests(
            auth -> {
              // Errors raised by a handler that was already authorized are rendered, not re-denied.
              auth.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll();
              auth.requestMatchers(HttpMethod.GET, PROBES).permitAll();
              if (docsPublic) {
                auth.requestMatchers(HttpMethod.GET, DOCS).permitAll();
              }
              for (PlatformSecurityContribution.PublicEndpoint endpoint : publicEndpoints) {
                auth.requestMatchers(endpoint.method(), endpoint.path()).permitAll();
              }
              auth.requestMatchers("/api/**").authenticated();
              auth.anyRequest().denyAll();
            })
        .csrf(csrf ->
            csrf.csrfTokenRepository(csrfTokens)
                .csrfTokenRequestHandler(new SpaCsrfTokenRequestHandler()))
        .cors(Customizer.withDefaults())
        .formLogin(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        // A denied request must not create a session to remember where it was going.
        .requestCache(cache -> cache.requestCache(new NullRequestCache()))
        .exceptionHandling(errors ->
            errors
                .authenticationEntryPoint(new EnvelopeAuthenticationEntryPoint(mapper))
                .accessDeniedHandler(new EnvelopeAccessDeniedHandler(mapper)));
    return http.build();
  }

  /** A contribution may open one method on one concrete path under {@code /api/}, nothing wider. */
  static PlatformSecurityContribution.PublicEndpoint checked(
      PlatformSecurityContribution.PublicEndpoint endpoint) {
    if (endpoint == null) {
      throw new IllegalStateException(
          "Refused public endpoint null: it must be one method on a concrete /api/ path.");
    }
    String path = endpoint.path();
    if (endpoint.method() == null
        || HttpMethod.TRACE.equals(endpoint.method())
        || path == null
        || !path.startsWith("/api/")
        || path.contains("*")
        || path.contains("{")
        || path.contains("..")
        || path.contains("?")
        || path.contains("#")
        || path.chars().anyMatch(Character::isWhitespace)) {
      throw new IllegalStateException(
          "Refused public endpoint "
              + endpoint
              + ": it must be one method on a concrete /api/ path.");
    }
    return endpoint;
  }
}
