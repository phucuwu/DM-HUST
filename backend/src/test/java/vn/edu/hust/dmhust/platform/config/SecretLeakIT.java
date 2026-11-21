package vn.edu.hust.dmhust.platform.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.sql.Connection;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import vn.edu.hust.dmhust.support.SharedPostgres;
import vn.edu.hust.fixtures.FixtureConfig;
import vn.edu.hust.fixtures.FixtureSecurity;

/**
 * AC-S1-F01-009-04: with sentinel database credentials, nothing the service logs or returns
 * contains them, on success and on failure.
 */
@SpringBootTest(
    // Everything at DEBUG: stricter than the listed packages of task T024.
    properties = {"logging.level.root=DEBUG"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(FixtureConfig.class)
@ExtendWith(OutputCaptureExtension.class)
class SecretLeakIT {

  private static final String SENTINEL_USER = "sentinel_user_7qx4";
  private static final String SENTINEL_PASSWORD = "Sentinel-Pa55-9Zk-41b7";
  private static final String DATABASE = createDatabaseOwnedBySentinel();

  @Autowired MockMvc mvc;

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    registry.add("DB_URL", () -> DATABASE);
    registry.add("DB_USERNAME", () -> SENTINEL_USER);
    registry.add("DB_PASSWORD", () -> SENTINEL_PASSWORD);
  }

  @Test
  @Tag("AC-S1-F01-009-04")
  void sentinelSecretsNeverAppearInLogsOrResponses(CapturedOutput output) throws Exception {
    List<String> bodies = new ArrayList<>();
    bodies.add(call(get("/api/fixtures/items").with(FixtureSecurity.testUser())));
    bodies.add(
        call(
            post("/api/fixtures/items")
                .with(FixtureSecurity.testUser())
                .with(SecurityMockMvcRequestPostProcessors.csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"leak-check\"}")));
    bodies.add(call(get("/api/fixtures/items/boom").with(FixtureSecurity.testUser())));
    bodies.add(call(get("/api/fixtures/items")));

    for (String secret : List.of(SENTINEL_USER, SENTINEL_PASSWORD)) {
      assertThat(output.getAll()).as("logs").doesNotContain(secret);
      assertThat(bodies).as("responses").noneMatch(b -> b.contains(secret));
    }
  }

  /** Returns the response body, or the failure text when the request ends in an exception. */
  private String call(RequestBuilder request) {
    try {
      return mvc.perform(request).andReturn().getResponse().getContentAsString();
    } catch (Exception e) {
      return String.valueOf(e);
    }
  }

  private static String createDatabaseOwnedBySentinel() {
    String url = SharedPostgres.freshDatabase();
    String name = SharedPostgres.databaseName(url);
    try (Connection c = SharedPostgres.connect(SharedPostgres.CONTAINER.getJdbcUrl());
        Statement s = c.createStatement()) {
      try (var r =
          s.executeQuery("SELECT 1 FROM pg_roles WHERE rolname = '" + SENTINEL_USER + "'")) {
        if (!r.next()) {
          s.execute("CREATE ROLE " + SENTINEL_USER + " LOGIN PASSWORD '" + SENTINEL_PASSWORD + "'");
        }
      }
      s.execute("ALTER DATABASE " + name + " OWNER TO " + SENTINEL_USER);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
    return url;
  }
}
