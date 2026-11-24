package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import jakarta.servlet.http.Cookie;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.edu.hust.dmhust.modules.identity.api.AuthController;
import vn.edu.hust.dmhust.modules.identity.api.MeController;
import vn.edu.hust.dmhust.modules.identity.application.account.query.DescribeAccount;
import vn.edu.hust.dmhust.modules.identity.application.auth.SessionGuard;
import vn.edu.hust.dmhust.modules.identity.application.auth.command.ChangePasswordHandler;
import vn.edu.hust.dmhust.modules.identity.application.auth.command.LogoutHandler;
import vn.edu.hust.dmhust.modules.identity.application.auth.command.RefreshCredentialHandler;
import vn.edu.hust.dmhust.modules.identity.application.auth.command.RegisterStudentHandler;
import vn.edu.hust.dmhust.modules.identity.application.auth.command.SignInHandler;
import vn.edu.hust.dmhust.platform.security.PlatformSecurityConfig;
import vn.edu.hust.dmhust.platform.time.TimeConfig;
import vn.edu.hust.dmhust.support.TestKeys;

/**
 * SD-05 on the identity endpoints: CSRF on every unsafe method, sign-in and registration included
 * (login CSRF), and a credentialed CORS allowlist that never answers {@code *}.
 */
@WebMvcTest(
    controllers = {AuthController.class, MeController.class},
    properties = {
      "DMS_JWT_SIGNING_KEY=" + TestKeys.JWT_SIGNING_KEY,
      "dms.cors.allowed-origins=" + CsrfCorsWebTest.ALLOWED
    })
@Import({
  PlatformSecurityConfig.class,
  IdentitySecurityConfig.class,
  RegistrationConfig.class,
  TimeConfig.class,
  AuthCookies.class,
  SecurityContextIdentityQueries.class
})
class CsrfCorsWebTest {

  static final String ALLOWED = "http://localhost:5173";
  private static final String OTHER = "https://evil.example";

  @Autowired MockMvc mvc;

  @MockitoBean RegisterStudentHandler registerStudent;
  @MockitoBean SignInHandler signIn;
  @MockitoBean DescribeAccount describe;
  @MockitoBean ChangePasswordHandler changePassword;
  @MockitoBean LogoutHandler logout;
  @MockitoBean RefreshCredentialHandler refresh;
  @MockitoBean SessionGuard sessions;

  @Test
  @Tag("AC-S1-F02-003-07")
  void everyUnsafeMethodWithoutAValidTokenIsCsrfInvalidSignInAndRegistrationIncluded()
      throws Exception {
    List<MockHttpServletRequestBuilder> unsafe =
        List.of(
            post("/api/auth/login"),
            post("/api/auth/register"),
            post("/api/auth/logout"),
            post("/api/auth/refresh"),
            post("/api/me/password"),
            put("/api/me/student-profile"),
            patch("/api/me"),
            delete("/api/me"));
    for (MockHttpServletRequestBuilder request : unsafe) {
      assertCsrfInvalid(request.contentType(MediaType.APPLICATION_JSON).content("{}"));
    }
    // A token header that does not match the cookie is refused too.
    assertCsrfInvalid(
        post("/api/auth/login")
            .cookie(new Cookie("XSRF-TOKEN", "cookie-value"))
            .header("X-XSRF-TOKEN", "another-value")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{}"));
    verifyNoInteractions(registerStudent, signIn, logout, refresh);
  }

  @Test
  @Tag("AC-S1-F02-003-07")
  void getCsrfTokenSetsTheReadableXsrfCookie() throws Exception {
    MockHttpServletResponse response = mvc.perform(get("/api/auth/csrf")).andReturn().getResponse();
    assertThat(response.getStatus()).isEqualTo(204);
    String cookie =
        response.getHeaders(HttpHeaders.SET_COOKIE).stream()
            .filter(c -> c.startsWith("XSRF-TOKEN="))
            .findFirst()
            .orElseThrow();
    assertThat(cookie).doesNotContain("HttpOnly").contains("Path=/");
  }

  @Test
  @Tag("AC-S1-F02-003-08")
  void onlyTheAllowedOriginGetsCredentialedCorsHeadersAndNeverAWildcard() throws Exception {
    for (String path : List.of("/api/auth/login", "/api/auth/refresh", "/api/me")) {
      MockHttpServletResponse allowed =
          mvc.perform(
                  options(path)
                      .header(HttpHeaders.ORIGIN, ALLOWED)
                      .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                      .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "X-XSRF-TOKEN"))
              .andReturn()
              .getResponse();
      assertThat(allowed.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isEqualTo(ALLOWED);
      assertThat(allowed.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS)).isEqualTo("true");

      MockHttpServletResponse other =
          mvc.perform(
                  options(path)
                      .header(HttpHeaders.ORIGIN, OTHER)
                      .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
              .andReturn()
              .getResponse();
      assertThat(other.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isNull();
      assertThat(other.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS)).isNull();

      for (MockHttpServletResponse response : List.of(allowed, other)) {
        assertThat(response.getHeaders(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
            .doesNotContain("*");
      }
    }
    MockHttpServletResponse simple =
        mvc.perform(get("/api/auth/csrf").header(HttpHeaders.ORIGIN, ALLOWED))
            .andReturn()
            .getResponse();
    assertThat(simple.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isEqualTo(ALLOWED);
  }

  private void assertCsrfInvalid(MockHttpServletRequestBuilder request) throws Exception {
    MockHttpServletResponse response = mvc.perform(request).andReturn().getResponse();
    assertThat(response.getStatus()).as(request.toString()).isEqualTo(403);
    assertThat(response.getContentAsString()).contains("\"code\":\"CSRF_INVALID\"");
  }
}
