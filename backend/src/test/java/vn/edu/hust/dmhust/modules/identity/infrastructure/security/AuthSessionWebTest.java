package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import jakarta.servlet.http.Cookie;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.hust.dmhust.modules.identity.api.AuthController;
import vn.edu.hust.dmhust.modules.identity.application.account.query.DescribeAccount;
import vn.edu.hust.dmhust.modules.identity.application.auth.SessionGuard;
import vn.edu.hust.dmhust.modules.identity.application.auth.command.LogoutHandler;
import vn.edu.hust.dmhust.modules.identity.application.auth.command.RefreshCredentialHandler;
import vn.edu.hust.dmhust.modules.identity.application.auth.command.RegisterStudentHandler;
import vn.edu.hust.dmhust.modules.identity.application.auth.command.SignInHandler;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.platform.security.PlatformSecurityConfig;
import vn.edu.hust.dmhust.platform.time.TimeConfig;
import vn.edu.hust.dmhust.support.TestKeys;

/** HTTP regression checks for credential delivery and registration throttling. */
@WebMvcTest(
    controllers = AuthController.class,
    properties = {
      "DMS_JWT_SIGNING_KEY=" + TestKeys.JWT_SIGNING_KEY,
      "dms.registration.rate-limit=2"
    })
@Import({
  PlatformSecurityConfig.class,
  IdentitySecurityConfig.class,
  RegistrationConfig.class,
  TimeConfig.class,
  AuthCookies.class,
  SecurityContextIdentityQueries.class
})
class AuthSessionWebTest {

  @Autowired MockMvc mvc;
  @Autowired DmsJwtCodec codec;

  @MockitoBean RegisterStudentHandler registerStudent;
  @MockitoBean SignInHandler signIn;
  @MockitoBean DescribeAccount describe;
  @MockitoBean LogoutHandler logout;
  @MockitoBean RefreshCredentialHandler refresh;
  @MockitoBean SessionGuard sessions;

  @Test
  void refreshUsesOnlyTheRefreshCookieAndDeliversCredentialsWithoutABody() throws Exception {
    UUID accountId = UUID.randomUUID();
    UUID sessionId = UUID.randomUUID();
    when(refresh.refresh("old-refresh"))
        .thenReturn(new RefreshCredentialHandler.Refreshed(accountId, sessionId, "new-refresh"));

    MockHttpServletResponse response =
        mvc.perform(
                post("/api/auth/refresh")
                    .with(csrf())
                    .cookie(new Cookie("refresh_token", "old-refresh")))
            .andReturn()
            .getResponse();

    assertThat(response.getStatus()).isEqualTo(204);
    assertThat(response.getContentAsString()).isEmpty();
    assertThat(response.getHeaders(HttpHeaders.SET_COOKIE)).hasSize(2);
    String access = response.getCookie("access_token").getValue();
    assertThat(codec.decode(access).accountId()).isEqualTo(accountId);
    assertThat(codec.decode(access).sessionId()).isEqualTo(sessionId);
    assertThat(response.getHeaders(HttpHeaders.SET_COOKIE))
        .anySatisfy(c ->
            assertThat(c)
                .startsWith("access_token=")
                .contains("Path=/api;", "Max-Age=600", "HttpOnly", "Secure", "SameSite=Lax"))
        .anySatisfy(c ->
            assertThat(c)
                .startsWith("refresh_token=new-refresh;")
                .contains("Path=/api/auth/refresh", "HttpOnly", "Secure", "SameSite=Strict")
                .doesNotContain("Max-Age", "Expires"));
    verify(refresh).refresh("old-refresh");
    verifyNoInteractions(sessions);
  }

  @Test
  void missingRefreshCredentialIsUnauthorizedAndDoesNotSetCookies() throws Exception {
    when(refresh.refresh(null)).thenThrow(IdentityErrorCode.AUTH_REQUIRED.toException());
    MockHttpServletResponse response =
        mvc.perform(post("/api/auth/refresh").with(csrf())).andReturn().getResponse();
    assertThat(response.getStatus()).isEqualTo(401);
    assertThat(response.getContentAsString()).contains("AUTH_REQUIRED");
    assertThat(response.getHeaders(HttpHeaders.SET_COOKIE)).isEmpty();
    verify(refresh).refresh(null);
  }

  @Test
  void logoutEndsTheAuthenticatedSessionAndExpiresBothCookies() throws Exception {
    UUID accountId = UUID.randomUUID();
    UUID sessionId = UUID.randomUUID();
    when(sessions.authenticate(accountId, sessionId, false))
        .thenReturn(
            Optional.of(
                new CurrentAccount(
                    accountId,
                    sessionId,
                    Classification.STUDENT,
                    Set.of(RoleCode.STUDENT),
                    false)));
    MockHttpServletResponse response =
        mvc.perform(
                post("/api/auth/logout")
                    .with(csrf())
                    .cookie(new Cookie("access_token", codec.encode(accountId, sessionId))))
            .andReturn()
            .getResponse();
    assertThat(response.getStatus()).isEqualTo(204);
    assertThat(response.getContentAsString()).isEmpty();
    assertThat(response.getHeaders(HttpHeaders.SET_COOKIE))
        .hasSize(2)
        .allSatisfy(c -> assertThat(c).contains("Max-Age=0", "HttpOnly", "Secure"))
        .anySatisfy(
            c -> assertThat(c).startsWith("access_token=;").contains("Path=/api;", "SameSite=Lax"))
        .anySatisfy(c ->
            assertThat(c)
                .startsWith("refresh_token=;")
                .contains("Path=/api/auth/refresh", "SameSite=Strict"));
    verify(logout).logout(sessionId);
  }

  @Test
  void registrationThrottleCountsFailedAttemptsAndReturnsRetryAfter() throws Exception {
    when(registerStudent.register("bad", "short"))
        .thenThrow(IdentityErrorCode.VALIDATION_FAILED.toException());
    for (int attempt = 0; attempt < 3; attempt++) {
      MockHttpServletResponse response =
          mvc.perform(
                  post("/api/auth/register")
                      .with(csrf())
                      .with(request -> {
                        request.setRemoteAddr("203.0.113.99");
                        return request;
                      })
                      .contentType(MediaType.APPLICATION_JSON)
                      .content("{\"email\":\"bad\",\"password\":\"short\"}"))
              .andReturn()
              .getResponse();
      assertThat(response.getStatus()).isEqualTo(attempt < 2 ? 400 : 429);
      assertThat(response.getHeaders(HttpHeaders.SET_COOKIE)).isEmpty();
      if (attempt == 2) {
        assertThat(response.getContentAsString()).contains("RATE_LIMITED");
        assertThat(Integer.parseInt(response.getHeader(HttpHeaders.RETRY_AFTER)))
            .isBetween(1, 3600);
      }
    }
    verify(registerStudent, times(2)).register("bad", "short");
  }
}
