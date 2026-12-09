package vn.edu.hust.dmhust.platform.management;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;
import vn.edu.hust.dmhust.support.AppRunner;
import vn.edu.hust.dmhust.support.Http;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * Verifies Prometheus metrics exposure and listener isolation on a separate management port, safe
 * defaults when unconfigured, and production runtime/HikariCP bounds.
 */
class PrometheusManagementIT {

  @Test
  void prometheusIsDisabledOnMainPortByDefault() {
    Map<String, String> props = AppRunner.database(SharedPostgres.freshDatabase());
    try (ConfigurableApplicationContext app = AppRunner.startWeb(props, null)) {
      String mainBase = AppRunner.baseUrl(app);
      assertThat(Http.get(mainBase + "/actuator/health/readiness").statusCode()).isEqualTo(200);

      HttpResponse<String> prom = Http.get(mainBase + "/actuator/prometheus");
      assertThat(prom.statusCode()).isIn(401, 403, 404);
      assertThat(prom.body()).doesNotContain("jvm_memory");

      assertRuntimeBounds(app);
    }
  }

  @Test
  void prometheusIsDeniedOnMainPortEvenWhenExposureIncludeIsOverriddenWithoutSeparatePort() {
    Map<String, String> props = AppRunner.database(SharedPostgres.freshDatabase());
    props.put("management.endpoints.web.exposure.include", "health,prometheus");
    try (ConfigurableApplicationContext app = AppRunner.startWeb(props, null)) {
      HttpResponse<String> prom = Http.get(AppRunner.baseUrl(app) + "/actuator/prometheus");
      assertThat(prom.statusCode()).isIn(401, 403, 404);
      assertThat(prom.body()).doesNotContain("jvm_memory");
    }
  }

  @Test
  void prometheusIsServedOnlyOnSeparateManagementPortWithListenerIsolation() throws Exception {
    Map<String, String> props = AppRunner.database(SharedPostgres.freshDatabase());
    props.put("management.server.port", "0");
    props.put("management.server.address", "127.0.0.1");

    try (ConfigurableApplicationContext app = AppRunner.startWeb(props, null)) {
      String mainPort = app.getEnvironment().getProperty("local.server.port");
      String mgmtPort = app.getEnvironment().getProperty("local.management.port");
      assertThat(mgmtPort).isNotBlank().isNotEqualTo(mainPort);

      String mainBase = "http://127.0.0.1:" + mainPort;
      String mgmtBase = "http://127.0.0.1:" + mgmtPort;

      HttpResponse<String> mainProm = Http.get(mainBase + "/actuator/prometheus");
      assertThat(mainProm.statusCode()).isIn(401, 403, 404);
      assertThat(mainProm.body()).doesNotContain("jvm_memory");

      HttpResponse<String> mgmtProm = Http.get(mgmtBase + "/actuator/prometheus");
      assertThat(mgmtProm.statusCode()).isEqualTo(200);
      assertThat(mgmtProm.body()).contains("# HELP").contains("jvm_").contains("hikaricp_");

      HttpResponse<String> mgmtReady = Http.get(mgmtBase + "/actuator/health/readiness");
      assertThat(mgmtReady.statusCode()).isEqualTo(200);
      assertThat(mgmtReady.body()).isEqualTo("{\"status\":\"UP\"}");

      // The management listener rejects non-allowlisted paths and non-read methods.
      assertThat(Http.get(mgmtBase + "/actuator/env").statusCode()).isEqualTo(403);
      assertThat(Http.get(mgmtBase + "/api/anything").statusCode()).isEqualTo(403);

      HttpRequest postProm =
          HttpRequest.newBuilder(URI.create(mgmtBase + "/actuator/prometheus"))
              .POST(HttpRequest.BodyPublishers.noBody())
              .build();
      HttpResponse<String> postResp =
          HttpClient.newHttpClient().send(postProm, HttpResponse.BodyHandlers.ofString());
      assertThat(postResp.statusCode()).isEqualTo(403);
    }
  }

  private static void assertRuntimeBounds(ConfigurableApplicationContext app) {
    assertThat(app.getEnvironment().getProperty("server.shutdown")).isEqualTo("graceful");
    assertThat(app.getEnvironment().getProperty("spring.lifecycle.timeout-per-shutdown-phase"))
        .isEqualTo("30s");

    HikariDataSource ds = (HikariDataSource) app.getBean(DataSource.class);
    assertThat(ds.getMaximumPoolSize()).isEqualTo(10);
    assertThat(ds.getMinimumIdle()).isEqualTo(2);
    assertThat(ds.getConnectionTimeout()).isEqualTo(5000L);
    assertThat(ds.getValidationTimeout()).isEqualTo(3000L);
    assertThat(ds.getLeakDetectionThreshold()).isEqualTo(60000L);
    assertThat(ds.getDataSourceProperties().getProperty("connectTimeout")).isEqualTo("5");
    assertThat(ds.getDataSourceProperties().getProperty("socketTimeout")).isEqualTo("30");
    assertThat(ds.getDataSourceProperties().getProperty("options"))
        .isEqualTo("-c statement_timeout=30000 -c lock_timeout=5000");
  }
}
