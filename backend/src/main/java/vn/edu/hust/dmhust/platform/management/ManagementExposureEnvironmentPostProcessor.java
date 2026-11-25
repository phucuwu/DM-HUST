package vn.edu.hust.dmhust.platform.management;

import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.actuate.autoconfigure.web.server.ManagementPortType;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySource;

/**
 * Exposes Prometheus metrics only when a separate internal management port is configured.
 *
 * <p>When {@code management.server.port} is unset, disabled, or equal to {@code server.port}, the
 * Prometheus endpoint stays disabled so port 8080 remains strictly locked down.
 */
public class ManagementExposureEnvironmentPostProcessor
    implements EnvironmentPostProcessor, Ordered {

  private static final String SOURCE_NAME = "dmsManagementExposure";

  @Override
  public void postProcessEnvironment(
      ConfigurableEnvironment environment, SpringApplication application) {
    MutablePropertySources sources = environment.getPropertySources();
    sources.remove(SOURCE_NAME);

    if (isSeparateManagementPort(environment)) {
      MapPropertySource enabled =
          new MapPropertySource(
              SOURCE_NAME,
              Map.of(
                  "management.server.address", "127.0.0.1",
                  "management.endpoints.web.exposure.include", "health,prometheus",
                  "management.endpoint.prometheus.access", "read_only"));
      String configSource = findFirstConfigSource(sources);
      if (configSource != null) {
        sources.addBefore(configSource, enabled);
      } else {
        sources.addLast(enabled);
      }
      return;
    }

    sources.addFirst(
        new MapPropertySource(
            SOURCE_NAME, Map.of("management.endpoint.prometheus.access", "none")));
  }

  @Override
  public int getOrder() {
    return Ordered.LOWEST_PRECEDENCE;
  }

  private static boolean isSeparateManagementPort(ConfigurableEnvironment environment) {
    String rawPort = environment.getProperty("management.server.port");
    if (rawPort == null || rawPort.isBlank()) {
      return false;
    }
    return ManagementPortType.get(environment) == ManagementPortType.DIFFERENT;
  }

  private static String findFirstConfigSource(MutablePropertySources sources) {
    for (PropertySource<?> source : sources) {
      if (source.getName().startsWith("Config resource")) {
        return source.getName();
      }
    }
    return null;
  }
}
