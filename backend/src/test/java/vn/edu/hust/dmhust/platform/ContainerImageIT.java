package vn.edu.hust.dmhust.platform;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.ImageFromDockerfile;
import vn.edu.hust.dmhust.support.Http;
import vn.edu.hust.dmhust.support.TestKeys;

/**
 * AC-S1-F01-010-01: the documented image, built from {@code backend/Dockerfile}, runs as a non-root
 * user and serves readiness and the security baseline, with only the three database settings
 * supplied through its environment. Building inside JUnit puts the result in the JUnit report.
 */
class ContainerImageIT {

  @Test
  @Tag("AC-S1-F01-010-01")
  void theImageRunsAsNonRootAndServesReadinessAndTheSecurityBaseline() throws Exception {
    ImageFromDockerfile image =
        new ImageFromDockerfile("dms-backend-it", true)
            .withDockerfile(Path.of("Dockerfile").toAbsolutePath());

    try (Network network = Network.newNetwork();
        PostgreSQLContainer<?> database =
            new PostgreSQLContainer<>("postgres:17")
                .withDatabaseName("dms")
                .withUsername("dms")
                .withNetwork(network)
                .withNetworkAliases("db")) {
      database.start();
      try (GenericContainer<?> app =
          new GenericContainer<>(image)
              .withNetwork(network)
              .withEnv("DB_URL", "jdbc:postgresql://db:5432/dms")
              .withEnv("DB_USERNAME", database.getUsername())
              .withEnv("DB_PASSWORD", database.getPassword())
              .withEnv("DMS_JWT_SIGNING_KEY", TestKeys.randomJwtKey())
              .withExposedPorts(8080)
              .waitingFor(
                  Wait.forHttp("/actuator/health/readiness")
                      .forStatusCode(200)
                      .withStartupTimeout(Duration.ofMinutes(3)))) {
        app.start();

        ExecResult uid = app.execInContainer("id", "-u");
        assertThat(uid.getExitCode()).isZero();
        assertThat(uid.getStdout().trim()).isNotEmpty().isNotEqualTo("0");

        String base = "http://" + app.getHost() + ":" + app.getMappedPort(8080);
        HttpResponse<String> ready = Http.get(base + "/actuator/health/readiness");
        assertThat(ready.statusCode()).isEqualTo(200);
        assertThat(ready.body()).isEqualTo("{\"status\":\"UP\"}");
        assertThat(Http.get(base + "/api/anything").statusCode()).isEqualTo(401);
      }
    }
  }
}
