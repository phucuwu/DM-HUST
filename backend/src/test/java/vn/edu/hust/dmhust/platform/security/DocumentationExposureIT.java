package vn.edu.hust.dmhust.platform.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.ConfigurableApplicationContext;
import vn.edu.hust.dmhust.support.AppRunner;
import vn.edu.hust.dmhust.support.Http;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * AC-S1-F01-008-01 and 008-02: the API documentation is public under {@code local} and {@code
 * shared-dev} only. Each case starts the real web server under that profile.
 */
class DocumentationExposureIT {

  private static final List<String> DOC_PATHS = List.of("/v3/api-docs", "/swagger-ui/index.html");

  @ParameterizedTest(name = "profile {0}")
  @ValueSource(strings = {"local", "shared-dev"})
  @Tag("AC-S1-F01-008-01")
  void documentationIsPublicUnderDevelopmentProfiles(String profile) {
    try (ConfigurableApplicationContext app = startWeb(profile)) {
      for (String path : DOC_PATHS) {
        HttpResponse<String> response = Http.get(AppRunner.baseUrl(app) + path);
        assertThat(response.statusCode()).as(path).isEqualTo(200);
      }
      assertThat(Http.get(AppRunner.baseUrl(app) + "/v3/api-docs").body()).contains("\"openapi\"");
    }
  }

  @ParameterizedTest(name = "profile {0}")
  @NullSource
  @ValueSource(strings = {"production-typo"})
  @Tag("AC-S1-F01-008-02")
  @Tag("AC-S3-F21-001-04")
  void documentationIsDeniedUnderEveryOtherProfile(String profile) {
    try (ConfigurableApplicationContext app = startWeb(profile)) {
      for (String path : DOC_PATHS) {
        HttpResponse<String> response = Http.get(AppRunner.baseUrl(app) + path);
        assertThat(response.statusCode()).as(path).isIn(401, 403, 404);
        assertThat(response.body())
            .as(path)
            .doesNotContainIgnoringCase("openapi")
            .doesNotContainIgnoringCase("swagger");
      }
    }
  }

  private static ConfigurableApplicationContext startWeb(String profile) {
    return AppRunner.startWeb(AppRunner.database(SharedPostgres.freshDatabase()), profile);
  }
}
