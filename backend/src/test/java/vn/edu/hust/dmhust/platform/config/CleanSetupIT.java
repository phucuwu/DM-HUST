package vn.edu.hust.dmhust.platform.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.contributor.Status;
import org.springframework.context.ConfigurableApplicationContext;
import vn.edu.hust.dmhust.support.AppRunner;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * AC-S1-F01-009-01: the documented setup works from a clean clone, and repeating it gives the same
 * result. The environment is built only from {@code .env.example}; the test fills in the values a
 * developer would type for the database. A variable missing from {@code .env.example} makes startup
 * fail, so the test fails too.
 */
class CleanSetupIT {

  @Test
  @Tag("AC-S1-F01-009-01")
  void setupFromEnvExampleReachesReadinessTwice() throws Exception {
    String db = SharedPostgres.freshDatabase();
    Map<String, String> env = environmentFromEnvExample(db);

    long changesetsAfterFirstStart;
    try (ConfigurableApplicationContext app = AppRunner.start(env, "local")) {
      assertReady(app);
      changesetsAfterFirstStart = changesetCount(db);
    }
    try (ConfigurableApplicationContext app = AppRunner.start(env, "local")) {
      assertReady(app);
    }
    assertThat(changesetCount(db)).isEqualTo(changesetsAfterFirstStart);
  }

  private static Map<String, String> environmentFromEnvExample(String db) throws Exception {
    Map<String, String> env = new LinkedHashMap<>();
    for (String line : Files.readAllLines(Path.of(".env.example"))) {
      String trimmed = line.trim();
      if (trimmed.isEmpty() || trimmed.startsWith("#")) {
        continue;
      }
      int eq = trimmed.indexOf('=');
      env.put(trimmed.substring(0, eq), trimmed.substring(eq + 1));
    }
    // What a developer types into .env for the local database.
    env.computeIfPresent("DB_URL", (k, v) -> db);
    env.computeIfPresent("DB_USERNAME", (k, v) -> SharedPostgres.CONTAINER.getUsername());
    env.computeIfPresent("DB_PASSWORD", (k, v) -> SharedPostgres.CONTAINER.getPassword());
    env.values().removeIf(String::isEmpty);
    return env;
  }

  private static void assertReady(ConfigurableApplicationContext app) {
    assertThat(app.getBean(HealthEndpoint.class).healthForPath("readiness").getStatus())
        .isEqualTo(Status.UP);
  }

  private static long changesetCount(String db) throws Exception {
    try (Connection c = SharedPostgres.connect(db);
        Statement s = c.createStatement();
        ResultSet r = s.executeQuery("SELECT count(*) FROM databasechangelog")) {
      r.next();
      return r.getLong(1);
    }
  }
}
