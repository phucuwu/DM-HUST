package vn.edu.hust.dmhust.platform.management;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

class ManagementExposureEnvironmentPostProcessorTest {

  private final ManagementExposureEnvironmentPostProcessor postProcessor =
      new ManagementExposureEnvironmentPostProcessor();

  @Test
  void disablesPrometheusWhenManagementPortIsUnset() {
    StandardEnvironment env = new StandardEnvironment();

    postProcessor.postProcessEnvironment(env, new SpringApplication());

    assertThat(env.getProperty("management.endpoint.prometheus.access")).isEqualTo("none");
  }

  @Test
  void disablesPrometheusWhenManagementPortIsBlankOrSameAsServerPort() {
    for (String port : new String[] {"", "   ", "-1", "8080"}) {
      StandardEnvironment env = new StandardEnvironment();
      env.getPropertySources()
          .addFirst(new MapPropertySource("test", Map.of("management.server.port", port)));

      postProcessor.postProcessEnvironment(env, new SpringApplication());

      assertThat(env.getProperty("management.endpoint.prometheus.access"))
          .as("port=" + port)
          .isEqualTo("none");
    }
  }

  @Test
  void enablesPrometheusWhenSeparateManagementPortIsConfigured() {
    for (String port : new String[] {"9090", "0"}) {
      StandardEnvironment env = new StandardEnvironment();
      env.getPropertySources()
          .addFirst(new MapPropertySource("test", Map.of("management.server.port", port)));

      postProcessor.postProcessEnvironment(env, new SpringApplication());

      assertThat(env.getProperty("management.endpoints.web.exposure.include"))
          .as("port=" + port)
          .isEqualTo("health,prometheus");
      assertThat(env.getProperty("management.endpoint.prometheus.access"))
          .as("port=" + port)
          .isEqualTo("read_only");
    }
  }

  @Test
  void respectsExplicitOperatorOverrideWhenSeparatePortIsConfigured() {
    StandardEnvironment env = new StandardEnvironment();
    env.getPropertySources()
        .addFirst(
            new MapPropertySource(
                "operator",
                Map.of(
                    "management.server.port", "9090",
                    "management.endpoint.prometheus.access", "none")));

    postProcessor.postProcessEnvironment(env, new SpringApplication());

    assertThat(env.getProperty("management.endpoint.prometheus.access")).isEqualTo("none");
  }
}
