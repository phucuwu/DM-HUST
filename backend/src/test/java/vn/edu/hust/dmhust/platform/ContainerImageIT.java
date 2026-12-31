package vn.edu.hust.dmhust.platform;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;
import vn.edu.hust.dmhust.support.Http;
import vn.edu.hust.dmhust.support.TestKeys;

/**
 * Verifies the deployed container contract and records JUnit evidence for AC-S1-F01-010-01 and
 * AC-S3-F23-001-02. One database serves every test method. One application container serves all but
 * the damaged-archive test, which starts its own.
 *
 * <p>CI passes the image it already built as {@code -Ddms.smoke.image}. Without it the test builds
 * the same root {@code Dockerfile} (backend, built frontend and proxy), so a local run checks the
 * image that ships rather than a backend-only one.
 */
class ContainerImageIT {

  private static final Pattern SCRIPT_ASSET = Pattern.compile("src=\"(/assets/[^\"]+\\.js)\"");

  private static String image;
  private static Network network;
  private static PostgreSQLContainer<?> database;
  private static GenericContainer<?> app;
  private static String base;

  @BeforeAll
  static void startTheImage() throws Exception {
    network = Network.newNetwork();
    database =
        new PostgreSQLContainer<>("postgres:17")
            .withDatabaseName("dms")
            .withUsername("dms")
            .withNetwork(network)
            .withNetworkAliases("db");
    database.start();
    app = applicationContainer(image());
    app.start();
    base = "http://" + app.getHost() + ":" + app.getMappedPort(8080);
  }

  @AfterAll
  static void stopTheImage() {
    if (app != null) {
      app.stop();
    }
    if (database != null) {
      database.stop();
    }
    if (network != null) {
      network.close();
    }
  }

  @Test
  @Tag("AC-S1-F01-010-01")
  void theImageRunsAsNonRootAndServesReadinessAndTheSecurityBaseline() throws Exception {
    ExecResult uid = app.execInContainer("id", "-u");
    assertThat(uid.getExitCode()).isZero();
    assertThat(uid.getStdout().trim()).isNotEmpty().isNotEqualTo("0");

    HttpResponse<String> ready = Http.get(base + "/actuator/health/readiness");
    assertThat(ready.statusCode()).isEqualTo(200);
    assertThat(ready.body()).isEqualTo("{\"status\":\"UP\"}");
    assertThat(Http.get(base + "/api/anything").statusCode()).isEqualTo(401);
    assertThat(Http.get(base + "/actuator/prometheus").statusCode()).isIn(401, 403, 404);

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

  /**
   * The image reports the commit it was built from, uncached, so a deploy's smoke check can prove
   * which commit runs (S3-F23). CI builds with {@code --build-arg DMS_BUILD_SHA} and passes the
   * same SHA as {@code -Ddms.smoke.commit}; a local build has neither and reports {@code unknown}.
   */
  @Test
  @Tag("AC-S3-F23-001-02")
  void theImageServesTheCommitItWasBuiltFromWithoutCaching() throws Exception {
    String expected = System.getProperty("dms.smoke.commit", "unknown");

    HttpResponse<String> version = Http.get(base + "/version.json");

    assertThat(version.statusCode()).isEqualTo(200);
    assertThat(version.headers().firstValue("Content-Type"))
        .hasValueSatisfying(value -> assertThat(value).contains("application/json"));
    assertThat(version.headers().firstValue("Cache-Control")).hasValue("no-store");
    assertThat(version.body().trim()).isEqualTo("{\"commit\":\"" + expected + "\"}");
  }

  /**
   * The JVM ignores an archive that does not fit it (other JRE build, changed jar) and only starts
   * slower, so nothing else would notice that the image build made a useless one.
   */
  @Test
  void theBackendRunsFromTheClassArchiveBuiltIntoTheImage() throws Exception {
    assertThat(mapsTheClassArchive(app)).isTrue();
  }

  /** Damage in the last region of the archive aborts a JVM that maps it unchecked. */
  @Test
  void aDamagedClassArchiveDoesNotStopTheBackend() throws Exception {
    String damageThenStart =
        "dd if=/dev/urandom of=/app/app.jsa bs=1 count=4096 conv=notrunc"
            + " seek=$(($(stat -c %s /app/app.jsa) - 8192)) && exec /app/entrypoint.sh";
    // Root only because the image's own user cannot write the archive.
    try (GenericContainer<?> damaged =
        applicationContainer(image())
            .withCreateContainerCmdModifier(
                cmd -> cmd.withUser("0").withEntrypoint("bash", "-c", damageThenStart))) {
      damaged.start();

      assertThat(mapsTheClassArchive(damaged)).isFalse();
    }
  }

  private static boolean mapsTheClassArchive(GenericContainer<?> container) throws Exception {
    return container
        .execInContainer("sh", "-c", "cat /proc/[0-9]*/maps")
        .getStdout()
        .contains("/app/app.jsa");
  }

  /** The image under test on the shared database. Starting it waits for readiness. */
  private static GenericContainer<?> applicationContainer(String image) {
    return new GenericContainer<>(DockerImageName.parse(image))
        .withNetwork(network)
        .withEnv("DB_URL", "jdbc:postgresql://db:5432/dms")
        .withEnv("DB_USERNAME", database.getUsername())
        .withEnv("DB_PASSWORD", database.getPassword())
        .withEnv("DMS_JWT_SIGNING_KEY", TestKeys.randomJwtKey())
        .withEnv("DMS_RATE_LIMIT_KEY", TestKeys.randomJwtKey())
        .withExposedPorts(8080)
        .waitingFor(
            Wait.forHttp("/actuator/health/readiness")
                .forStatusCode(200)
                .withStartupTimeout(Duration.ofMinutes(3)));
  }

  private static String image() throws IOException, InterruptedException {
    if (image == null) {
      String smokeImage = System.getProperty("dms.smoke.image");
      image = smokeImage != null ? smokeImage : buildRootImage();
    }
    return image;
  }

  /**
   * Builds the root {@code Dockerfile} with the Docker CLI, as the deploy workflow does.
   * Testcontainers' own builder misreads the root {@code .dockerignore} (it starts with {@code **})
   * and sends an empty context. The fixed tag keeps the build cache warm between runs.
   */
  private static String buildRootImage() throws IOException, InterruptedException {
    String tag = "dms-image-it:local";
    // The tests run from backend/; the root Dockerfile's context is the repository root.
    Process build =
        new ProcessBuilder("docker", "build", "--quiet", "--tag", tag, ".")
            .directory(Path.of("..").toAbsolutePath().normalize().toFile())
            .redirectErrorStream(true)
            .start();
    String output = new String(build.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
    if (build.waitFor() != 0) {
      throw new IllegalStateException(
          "docker build of the root Dockerfile failed (exit "
              + build.exitValue()
              + "). Run `docker build .` from the repository root to see why.\n"
              + output);
    }
    return tag;
  }
}
