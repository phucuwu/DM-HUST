package vn.edu.hust.dmhust.platform.config;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/** Maps Heroku's PostgreSQL URL to the application's existing database settings. */
public class DatabaseUrlEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {
  @Override
  public void postProcessEnvironment(
      ConfigurableEnvironment environment, SpringApplication application) {
    String value = environment.getProperty("DATABASE_URL");
    if (value == null || value.isBlank()) return;
    try {
      URI uri = URI.create(value);
      String[] credentials = uri.getRawUserInfo().split(":", 2);
      if (!("postgres".equals(uri.getScheme()) || "postgresql".equals(uri.getScheme()))
          || uri.getHost() == null
          || uri.getRawPath() == null
          || uri.getRawPath().length() < 2
          || credentials.length != 2
          || credentials[0].isEmpty()
          || credentials[1].isEmpty()
          || uri.getRawQuery() != null
          || uri.getFragment() != null) {
        throw new IllegalArgumentException();
      }
      String rawHost = uri.getHost();
      String host =
          rawHost.contains(":") && !(rawHost.startsWith("[") && rawHost.endsWith("]"))
              ? "[" + rawHost + "]"
              : rawHost;
      String port = uri.getPort() == -1 ? "" : ":" + uri.getPort();
      environment
          .getPropertySources()
          .addLast(
              new MapPropertySource(
                  "herokuDatabaseUrl",
                  Map.of(
                      "DB_URL",
                      "jdbc:postgresql://" + host + port + uri.getRawPath() + "?sslmode=require",
                      "DB_USERNAME",
                      decode(credentials[0]),
                      "DB_PASSWORD",
                      decode(credentials[1]))));
    } catch (RuntimeException e) {
      throw new IllegalStateException(
          "DATABASE_URL must be a valid PostgreSQL URL with credentials and no query parameters.");
    }
  }

  private static String decode(String value) {
    return URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8);
  }

  @Override
  public int getOrder() {
    return Ordered.LOWEST_PRECEDENCE;
  }
}
