package vn.edu.hust.dmhust.modules.identity.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.edu.hust.dmhust.modules.identity.api.MeController;
import vn.edu.hust.dmhust.modules.identity.application.account.AccountViewResult;
import vn.edu.hust.dmhust.modules.identity.application.account.ManageAccountHandler;
import vn.edu.hust.dmhust.modules.identity.application.account.ReadAccountHandler;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.application.session.ReadSessionHandler;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.AuthCookies;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.IdentitySecurityConfig;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.SecurityContextIdentityQueries;
import vn.edu.hust.dmhust.platform.security.PlatformSecurityConfig;
import vn.edu.hust.dmhust.platform.time.TimeConfig;
import vn.edu.hust.dmhust.support.TestKeys;

/**
 * DEC BQ-27c: while the password is temporary, only {@code changePassword} and {@code logout} (and
 * the CSRF token they need) pass the real security chain; everything else, {@code getMe} included,
 * is 403 {@code PASSWORD_CHANGE_REQUIRED}, ahead of the pre-approval gate.
 */
@WebMvcTest(
    controllers = MeController.class,
    properties = {
      "DMS_JWT_SIGNING_KEY=" + TestKeys.JWT_SIGNING_KEY,
      "DMS_RATE_LIMIT_KEY=" + TestKeys.JWT_SIGNING_KEY
    })
@Import({
  PlatformSecurityConfig.class,
  IdentitySecurityConfig.class,
  TimeConfig.class,
  SecurityContextIdentityQueries.class
})
class ForcedPasswordChangeWebTest {

  private static final String REQUIRED = "\"code\":\"PASSWORD_CHANGE_REQUIRED\"";

  @Autowired MockMvc mvc;
  @Autowired DmsJwtCodec codec;

  @MockitoBean ManageSessionHandler manageSessions;
  @MockitoBean ReadSessionHandler readSessions;
  @MockitoBean ReadAccountHandler readAccounts;
  @MockitoBean ManageAccountHandler manageAccounts;

  @Test
  @Tag("AC-S1-F02-011-07")
  void everyOperationButChangePasswordAndLogoutIsPasswordChangeRequired() throws Exception {
    String token = signedIn(Classification.STAFF, RoleCode.SYSTEM_ADMINISTRATOR, true);
    for (MockHttpServletRequestBuilder blocked :
        List.of(
            get("/api/me"),
            get("/api/student-profiles"),
            put("/api/me/student-profile").with(csrf()),
            delete("/api/accounts/" + UUID.randomUUID()).with(csrf()),
            post("/api/accounts").with(csrf()))) {
      MockHttpServletResponse response = perform(blocked, token);
      assertThat(response.getStatus()).isEqualTo(403);
      assertThat(response.getContentAsString()).contains(REQUIRED);
    }
    for (MockHttpServletRequestBuilder allowed :
        List.of(
            post("/api/me/password").with(csrf()),
            post("/api/auth/logout").with(csrf()),
            post("/api/auth/refresh").with(csrf()),
            post("/api/auth/login").with(csrf()),
            get("/api/auth/csrf"))) {
      MockHttpServletResponse response = perform(allowed, token);
      assertThat(response.getContentAsString()).doesNotContain(REQUIRED);
      assertThat(response.getStatus()).isNotEqualTo(403);
    }
  }

  @Test
  @Tag("AC-S1-F02-011-07")
  void aStudentWithATemporaryPasswordIsToldToChangeItBeforeAnythingElse() throws Exception {
    String token = signedIn(Classification.STUDENT, RoleCode.STUDENT, true);
    MockHttpServletResponse response = perform(get("/api/student-profiles"), token);
    assertThat(response.getStatus()).isEqualTo(403);
    assertThat(response.getContentAsString()).contains(REQUIRED);
  }

  @Test
  @Tag("AC-S1-F02-011-07")
  void onceThePasswordIsNotTemporaryGetMeAnswers() throws Exception {
    UUID id = UUID.randomUUID();
    when(readAccounts.describe(any(CurrentAccount.class)))
        .thenReturn(
            new AccountViewResult(
                id,
                "admin@example.test",
                vn.edu.hust.dmhust.modules.identity.domain.Classification.STAFF,
                "Admin",
                List.of(),
                false,
                null));
    String token = signedIn(id, Classification.STAFF, RoleCode.SYSTEM_ADMINISTRATOR, false);
    MockHttpServletResponse response = perform(get("/api/me"), token);
    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(response.getContentAsString()).contains("\"email\":\"admin@example.test\"");
  }

  private String signedIn(Classification classification, RoleCode role, boolean mustChange) {
    return signedIn(UUID.randomUUID(), classification, role, mustChange);
  }

  private String signedIn(
      UUID accountId, Classification classification, RoleCode role, boolean mustChange) {
    UUID sessionId = UUID.randomUUID();
    when(manageSessions.authenticate(any(), any()))
        .thenReturn(
            Optional.of(
                new CurrentAccount(
                    accountId, sessionId, classification, Set.of(role), mustChange)));
    when(readSessions.authenticate(any(), any()))
        .thenReturn(
            Optional.of(
                new CurrentAccount(
                    accountId, sessionId, classification, Set.of(role), mustChange)));
    return codec.encode(accountId, sessionId);
  }

  private MockHttpServletResponse perform(MockHttpServletRequestBuilder request, String token)
      throws Exception {
    return mvc.perform(request.cookie(new Cookie(AuthCookies.ACCESS, token)))
        .andReturn()
        .getResponse();
  }
}
