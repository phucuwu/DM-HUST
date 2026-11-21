package vn.edu.hust.dmhust.platform.security;

import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * The cross-origin allowlist from {@code DMS_CORS_ALLOWED_ORIGINS} (SD-05, research R4). Empty
 * means no CORS headers at all; a wildcard stops startup.
 */
// TRACE: US-S1-F01-008 AC-S1-F01-008-05
@Configuration(proxyBeanMethods = false)
public class CorsPolicyConfiguration {

  static final List<String> METHODS = List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS");
  static final List<String> HEADERS =
      List.of("Content-Type", "X-XSRF-TOKEN", "X-Background-Request");

  @Bean
  // TRACE: US-S1-F02-003 AC-S1-F02-003-08
  CorsConfigurationSource corsConfigurationSource(
      @Value("${dms.cors.allowed-origins:}") String allowedOrigins) {
    List<String> origins =
        Arrays.stream(allowedOrigins.split(","))
            .map(String::trim)
            .filter(o -> !o.isEmpty())
            .toList();
    if (origins.stream().anyMatch(o -> o.contains("*"))) {
      throw new IllegalStateException(
          "DMS_CORS_ALLOWED_ORIGINS must list exact origins; a wildcard is not allowed.");
    }
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    if (origins.isEmpty()) {
      return source;
    }
    CorsConfiguration config = new CorsConfiguration();
    config.setAllowedOrigins(origins);
    config.setAllowCredentials(true);
    config.setAllowedMethods(METHODS);
    config.setAllowedHeaders(HEADERS);
    source.registerCorsConfiguration("/api/**", config);
    return source;
  }
}
