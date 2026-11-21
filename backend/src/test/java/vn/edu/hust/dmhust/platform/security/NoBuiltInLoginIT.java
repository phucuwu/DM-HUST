package vn.edu.hust.dmhust.platform.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.HttpCookie;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import vn.edu.hust.dmhust.support.AppRunner;
import vn.edu.hust.dmhust.support.Http;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * AC-S1-F01-003-05: no built-in login, default user or generated password. Runs against the real
 * web server under the default profile.
 *
 * <p>An unsafe request without a CSRF token gets 403 {@code CSRF_INVALID} before authentication is
 * considered (AC-S1-F01-008-06; S1-F02 requires the same for its own login). With a valid token,
 * the same unauthenticated request gets 401.
 */
@ExtendWith(OutputCaptureExtension.class)
class NoBuiltInLoginIT {

  private static final List<String> METHODS =
      List.of("GET", "HEAD", "OPTIONS", "POST", "PUT", "PATCH", "DELETE");
  private static final List<String> SAFE = List.of("GET", "HEAD", "OPTIONS");
  private static final String BASIC =
      "Basic "
          + Base64.getEncoder().encodeToString("user:password".getBytes(StandardCharsets.UTF_8));

  @Test
  @Tag("AC-S1-F01-003-05")
  void noRouteAcceptsAnUnauthenticatedOrBuiltInLogin(CapturedOutput output) {
    try (ConfigurableApplicationContext app =
        AppRunner.startWeb(AppRunner.database(SharedPostgres.freshDatabase()), null)) {
      String base = AppRunner.baseUrl(app);
      String api = base + "/api/anything";

      for (String method : METHODS) {
        for (Map<String, String> headers :
            List.of(Map.<String, String>of(), Map.of("Authorization", BASIC))) {
          HttpResponse<String> response = Http.send(method, api, headers, null);
          if (SAFE.contains(method)) {
            assertThat(response.statusCode()).as(method + " " + headers).isEqualTo(401);
          } else {
            assertThat(response.statusCode()).as(method + " " + headers).isEqualTo(403);
            assertThat(response.body()).contains("CSRF_INVALID");
          }
        }
      }

      // With a valid CSRF token, an unsafe request without authentication is a plain 401.
      String token = csrfCookie(Http.get(api));
      for (String method : List.of("POST", "PUT", "PATCH", "DELETE")) {
        for (Map<String, String> auth :
            List.of(Map.<String, String>of(), Map.of("Authorization", BASIC))) {
          Map<String, String> headers = new HashMap<>(auth);
          headers.put("Cookie", "XSRF-TOKEN=" + token);
          headers.put("X-XSRF-TOKEN", token);
          HttpResponse<String> response = Http.send(method, api, headers, null);
          assertThat(response.statusCode()).as(method + " with token " + auth).isEqualTo(401);
          assertThat(response.body()).contains("AUTH_REQUIRED");
        }
      }

      // A form-login style post and the login page do not exist.
      HttpResponse<String> form =
          Http.send(
              "POST",
              base + "/login",
              Map.of("Content-Type", "application/x-www-form-urlencoded"),
              "username=user&password=password");
      assertThat(form.statusCode()).isBetween(400, 499);
      HttpResponse<String> loginPage = Http.get(base + "/login");
      assertThat(loginPage.statusCode()).isBetween(400, 499);
      assertThat(loginPage.body()).doesNotContainIgnoringCase("<form");
      assertThat(Http.get(base + "/logout").statusCode()).isBetween(400, 499);
    }
    assertThat(output.getAll())
        .doesNotContain("Using generated security password")
        .doesNotContain("generated security password");
  }

  private static String csrfCookie(HttpResponse<String> response) {
    return response.headers().allValues("Set-Cookie").stream()
        .flatMap(header -> HttpCookie.parse(header).stream())
        .filter(cookie -> cookie.getName().equals("XSRF-TOKEN"))
        .map(HttpCookie::getValue)
        .findFirst()
        .orElseThrow(() -> new AssertionError("No XSRF-TOKEN cookie was issued"));
  }
}
