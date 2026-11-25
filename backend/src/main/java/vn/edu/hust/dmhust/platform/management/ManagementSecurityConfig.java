package vn.edu.hust.dmhust.platform.management;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.actuate.autoconfigure.endpoint.web.WebEndpointProperties;
import org.springframework.boot.actuate.autoconfigure.web.server.ConditionalOnManagementPort;
import org.springframework.boot.actuate.autoconfigure.web.server.ManagementPortType;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.savedrequest.NullRequestCache;

/**
 * Isolates the separate internal management listener so only health probes and Prometheus scrapes
 * are reachable on it, while port 8080 remains governed solely by {@code PlatformSecurityConfig}.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnManagementPort(ManagementPortType.DIFFERENT)
public class ManagementSecurityConfig {

  @Bean
  @Order(Ordered.HIGHEST_PRECEDENCE)
  SecurityFilterChain managementSecurityFilterChain(
      HttpSecurity http, WebEndpointProperties webEndpoints, Environment environment)
      throws Exception {
    String basePath = normalizeBasePath(webEndpoints.getBasePath());
    String[] allowed = {
      basePath + "/health",
      basePath + "/health/readiness",
      basePath + "/health/liveness",
      basePath + "/prometheus"
    };

    return http.securityMatcher(request -> isManagementListener(request, environment))
        .authorizeHttpRequests(auth -> {
          auth.requestMatchers(HttpMethod.GET, allowed).permitAll();
          auth.requestMatchers(HttpMethod.HEAD, allowed).permitAll();
          auth.anyRequest().denyAll();
        })
        .csrf(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .requestCache(cache -> cache.requestCache(new NullRequestCache()))
        .exceptionHandling(errors ->
            errors
                .authenticationEntryPoint((req, res, ex) -> writeForbidden(res))
                .accessDeniedHandler((req, res, ex) -> writeForbidden(res)))
        .build();
  }

  private static boolean isManagementListener(HttpServletRequest request, Environment environment) {
    Integer mgmtPort = environment.getProperty("local.management.port", Integer.class);
    Integer serverPort = environment.getProperty("local.server.port", Integer.class);
    return mgmtPort != null && !mgmtPort.equals(serverPort) && request.getLocalPort() == mgmtPort;
  }

  private static void writeForbidden(HttpServletResponse response) throws java.io.IOException {
    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.getWriter().write("{\"status\":403,\"error\":\"Forbidden\"}");
  }

  private static String normalizeBasePath(String basePath) {
    if (basePath == null || basePath.isBlank() || "/".equals(basePath)) {
      return "";
    }
    return basePath.endsWith("/") ? basePath.substring(0, basePath.length() - 1) : basePath;
  }
}
