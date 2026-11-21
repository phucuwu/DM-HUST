package vn.edu.hust.dmhust.platform.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.containers.PostgreSQLContainer;
import vn.edu.hust.dmhust.support.AppRunner;
import vn.edu.hust.dmhust.support.Http;

/**
 * AC-S1-F01-008-03 and 008-04: the readiness probe is public and reveals only a status; no other
 * management endpoint is reachable.
 *
 * <p>The class pauses its <b>own</b> PostgreSQL container, never the shared one, so other tests are
 * not disturbed.
 */
class HealthProbeIT {

  private static final String READINESS = "/actuator/health/readiness";

  private static final PostgreSQLContainer<?> OWN_DATABASE =
      new PostgreSQLContainer<>("postgres:17").withDatabaseName("dms").withUsername("dms");

  private static ConfigurableApplicationContext app;

  @BeforeAll
  static void start() {
    OWN_DATABASE.start();
    app =
        AppRunner.startWeb(
            Map.of(
                // A paused database must not hang the probe: bound every network wait.
                "DB_URL",
                OWN_DATABASE.getJdbcUrl() + "&socketTimeout=3&connectTimeout=2",
                "DB_USERNAME",
                OWN_DATABASE.getUsername(),
                "DB_PASSWORD",
                OWN_DATABASE.getPassword(),
                "spring.datasource.hikari.connection-timeout",
                "1000",
                "spring.datasource.hikari.validation-timeout",
                "500"),
            null);
  }

  @AfterAll
  static void stop() {
    if (app != null) {
      app.close();
    }
    OWN_DATABASE.stop();
  }

  @Test
  @Tag("AC-S1-F01-008-03")
  void readinessFollowsTheDatabaseAndRevealsOnlyTheStatus() {
    HttpResponse<String> up = Http.get(url(READINESS));
    assertThat(up.statusCode()).isEqualTo(200);
    assertThat(up.body()).isEqualTo("{\"status\":\"UP\"}");

    var docker = OWN_DATABASE.getDockerClient();
    docker.pauseContainerCmd(OWN_DATABASE.getContainerId()).exec();
    try {
      HttpResponse<String> down = awaitStatus(503);
      assertThat(down.body()).isEqualTo("{\"status\":\"DOWN\"}");
      assertRevealsNothing(down.body());
    } finally {
      docker.unpauseContainerCmd(OWN_DATABASE.getContainerId()).exec();
    }

    HttpResponse<String> again = awaitStatus(200);
    assertThat(again.body()).isEqualTo("{\"status\":\"UP\"}");
    assertRevealsNothing(up.body());
  }

  @Test
  @Tag("AC-S1-F01-008-03")
  void livenessIsPublicAndRevealsOnlyTheStatus() {
    HttpResponse<String> live = Http.get(url("/actuator/health/liveness"));
    assertThat(live.statusCode()).isEqualTo(200);
    assertThat(live.body()).isEqualTo("{\"status\":\"UP\"}");
  }

  @Test
  @Tag("AC-S1-F01-008-04")
  void noOtherManagementEndpointIsReachable() {
    for (String path :
        List.of(
            "/actuator",
            "/actuator/health",
            "/actuator/env",
            "/actuator/beans",
            "/actuator/configprops",
            "/actuator/metrics",
            "/actuator/loggers",
            "/actuator/info",
            "/actuator/mappings",
            "/actuator/heapdump",
            "/actuator/threaddump")) {
      HttpResponse<String> response = Http.get(url(path));
      assertThat(response.statusCode()).as(path).isIn(401, 403, 404);
      assertThat(response.body())
          .as(path)
          .doesNotContain("propertySources")
          .doesNotContain("activeProfiles")
          .doesNotContain("contexts")
          .doesNotContain("_links")
          .doesNotContain("levels")
          .doesNotContain("\"names\"")
          .doesNotContain("\"status\"");
    }
  }

  private static void assertRevealsNothing(String body) {
    assertThat(body)
        .doesNotContain("components")
        .doesNotContain("details")
        .doesNotContainIgnoringCase("postgres")
        .doesNotContain("localhost")
        .doesNotContain(OWN_DATABASE.getHost())
        .doesNotContainIgnoringCase("exception")
        .doesNotContainIgnoringCase("version");
  }

  private static HttpResponse<String> awaitStatus(int status) {
    Instant deadline = Instant.now().plus(Duration.ofSeconds(30));
    HttpResponse<String> last;
    do {
      last = Http.get(url(READINESS));
      if (last.statusCode() == status) {
        return last;
      }
    } while (Instant.now().isBefore(deadline));
    throw new AssertionError("Readiness never returned " + status + "; last: " + last.body());
  }

  private static String url(String path) {
    return AppRunner.baseUrl(app) + path;
  }
}
