package vn.edu.hust.dmhust.platform;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.ImageFromDockerfile;
import org.testcontainers.utility.DockerImageName;
import vn.edu.hust.dmhust.support.Http;
import vn.edu.hust.dmhust.support.TestKeys;

/** Verifies the deployed container contract and records JUnit evidence for AC-S1-F01-010-01. */
class ContainerImageIT {

  private static final Pattern SCRIPT_ASSET = Pattern.compile("src=\"(/assets/[^\"]+\\.js)\"");

  @Test
  @Tag("AC-S1-F01-010-01")
  void theImageRunsAsNonRootAndServesReadinessAndTheSecurityBaseline() throws Exception {
    String railwayImage = System.getProperty("dms.smoke.image");

    try (Network network = Network.newNetwork();
        PostgreSQLContainer<?> database =
            new PostgreSQLContainer<>("postgres:17")
                .withDatabaseName("dms")
                .withUsername("dms")
                .withNetwork(network)
                .withNetworkAliases("db")) {
      database.start();
      try (GenericContainer<?> app =
          applicationContainer(railwayImage)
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
        assertThat(Http.get(base + "/actuator/prometheus").statusCode()).isIn(401, 403, 404);

        if (railwayImage != null) {
          HttpResponse<String> login = Http.get(base + "/dang-nhap");
          assertThat(login.statusCode()).isEqualTo(200);
          assertThat(login.body()).contains("<div id=\"root\"></div>");
          var script = SCRIPT_ASSET.matcher(login.body());
          assertThat(script.find()).as("login page references a bundled script").isTrue();
          HttpResponse<String> asset = Http.get(base + script.group(1));
          assertThat(asset.statusCode()).isEqualTo(200);
          assertThat(asset.headers().firstValue("Content-Type"))
              .hasValueSatisfying(value -> assertThat(value).contains("javascript"));
          assertThat(asset.body()).isNotBlank();
        }
      }
    }
  }

  private static GenericContainer<?> applicationContainer(String railwayImage) {
    if (railwayImage != null) {
      return new GenericContainer<>(DockerImageName.parse(railwayImage));
    }
    return new GenericContainer<>(
        new ImageFromDockerfile("dms-backend-it", true)
            .withDockerfile(Path.of("Dockerfile").toAbsolutePath()));
  }
}
