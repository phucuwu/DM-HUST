package vn.edu.hust.dmhust.modules.identity.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.identity.api.AuthController;
import vn.edu.hust.dmhust.modules.identity.application.account.ManageAccountHandler;
import vn.edu.hust.dmhust.modules.identity.application.account.ReadAccountHandler;
import vn.edu.hust.dmhust.modules.identity.application.audit.IdentityAuditEvents;
import vn.edu.hust.dmhust.modules.identity.application.port.read.AccountReadRepository;
import vn.edu.hust.dmhust.modules.identity.application.port.read.AccountSummaryRow;
import vn.edu.hust.dmhust.modules.identity.application.port.read.SessionReadRepository;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.application.session.ReadSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.AccountRole;
import vn.edu.hust.dmhust.modules.identity.domain.LockoutPolicy;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.domain.SignInAccount;
import vn.edu.hust.dmhust.modules.identity.domain.UserAccount;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountWriteRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.AuthCookies;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.IdentitySecurityConfig;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.PasswordHashingConfig;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.RegistrationConfig;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.SecurityContextIdentityQueries;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.security.PlatformSecurityConfig;
import vn.edu.hust.dmhust.platform.time.TimeConfig;
import vn.edu.hust.dmhust.support.TestKeys;

/**
 * {@code POST /api/auth/login} through the real security chain, controller and {@link
 * ManageSessionHandler}, with the persistence mocked (contracts/identity-api.yaml operation {@code
 * login}). The database side, the lock timing and the races are the {@code Login*IT} and {@code
 * SignIn*IT} tests.
 */
@WebMvcTest(
    controllers = AuthController.class,
    properties = {
      "DMS_JWT_SIGNING_KEY=" + TestKeys.JWT_SIGNING_KEY,
      "DMS_RATE_LIMIT_KEY=" + TestKeys.JWT_SIGNING_KEY
    })
@Import({
  PlatformSecurityConfig.class,
  IdentitySecurityConfig.class,
  PasswordHashingConfig.class,
  RegistrationConfig.class,
  TimeConfig.class,
  AuthCookies.class,
  SecurityContextIdentityQueries.class,
  IdentityAuditEvents.class,
  ManageSessionHandler.class,
  ReadAccountHandler.class
})
class LoginWebTest {

  private static final String EMAIL = "student@example.edu.vn";
  private static final String PASSWORD = "a long passphrase";

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;

  @MockitoBean AccountReadRepository accounts;
  @MockitoBean AccountWriteRepository writeAccounts;
  @MockitoBean SessionReadRepository readSessions;
  @MockitoBean SessionWriteRepository writeSessions;
  @MockitoBean AuditRecorder audit;
  @MockitoBean PlatformTransactionManager transactions;
  @MockitoBean ReadSessionHandler readSessionHandler;
  @MockitoBean ManageAccountHandler manageAccounts;

  private UserAccount account;

  @BeforeEach
  void anActiveStudent() {
    when(transactions.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
    UUID id = UUID.randomUUID();
    account =
        UserAccount.newStudent(
            id, EMAIL, PasswordHashingConfig.defaultHasher().hash(PASSWORD), Instant.now());
    when(accounts.findByLoginEmail(anyString())).thenReturn(Optional.empty());
    when(accounts.findByLoginEmail(EMAIL)).thenReturn(Optional.of(account));
    when(accounts.findById(id)).thenReturn(Optional.of(account));
    when(accounts.findSummaryById(id))
        .thenReturn(
            Optional.of(
                new AccountSummaryRow(
                    id,
                    EMAIL,
                    account.classification(),
                    account.fullName(),
                    account.mustChangePassword(),
                    List.of("STUDENT"))));
    when(accounts.findRolesByAccountId(id))
        .thenReturn(List.of(AccountRole.assign(id, RoleCode.STUDENT, Instant.now(), null)));
    when(writeAccounts.lockForSignIn(id))
        .thenReturn(Optional.of(new SignInAccount(true, null, 1, account.passwordHash())));
    when(writeAccounts.recordFailedSignIn(any(), any()))
        .thenReturn(new LockoutPolicy.State(1, null));
  }

  @Test
  @Tag("AC-S1-F02-011-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-87")
  void aCorrectPasswordSetsBothCookiesWithTheSd05AttributesAndReturnsTheAccount() throws Exception {
    MockHttpServletResponse response =
        mvc.perform(login("  " + EMAIL + " ", PASSWORD)).andReturn().getResponse();

    assertThat(response.getStatus()).isEqualTo(200);
    List<String> cookies = response.getHeaders(HttpHeaders.SET_COOKIE);
    String access = cookie(cookies, AuthCookies.ACCESS);
    assertThat(access)
        .contains("Path=/api;")
        .contains("Max-Age=600")
        .contains("HttpOnly")
        .contains("Secure")
        .contains("SameSite=Lax")
        .doesNotContain("Domain=");
    String refresh = cookie(cookies, AuthCookies.REFRESH);
    assertThat(refresh)
        .contains("Path=/api/auth/refresh")
        .contains("HttpOnly")
        .contains("Secure")
        .contains("SameSite=Strict")
        .doesNotContain("Max-Age")
        .doesNotContain("Expires");

    JsonNode data = json.readTree(response.getContentAsString()).get("data");
    assertThat(data.get("accountId").asText()).isEqualTo(account.id().toString());
    assertThat(data.get("email").asText()).isEqualTo(EMAIL);
    assertThat(data.get("classification").asText()).isEqualTo("STUDENT");
    assertThat(data.get("roles").toString()).isEqualTo("[\"STUDENT\"]");
    assertThat(data.get("mustChangePassword").asBoolean()).isFalse();
    assertThat(data.get("profileStatus").asText()).isEqualTo("NOT_SUBMITTED");
    String body = response.getContentAsString();
    assertThat(body)
        .as("no token or hash in the body")
        .doesNotContain(value(access))
        .doesNotContain(value(refresh))
        .doesNotContain("argon2")
        .doesNotContain(PASSWORD);
    verify(writeSessions).openSession(any(), any(), any(), any());
    verify(accounts).findByLoginEmail(EMAIL);
  }

  @Test
  @Tag("AC-S1-F02-011-02")
  @Tag("AC-S1-F02-011-08")
  void anUnknownEmailAWrongPasswordAndALockedAccountGiveByteIdenticalAnswers() throws Exception {
    MockHttpServletResponse unknown =
        mvc.perform(login("nobody@example.edu.vn", PASSWORD)).andReturn().getResponse();
    MockHttpServletResponse wrong =
        mvc.perform(login(EMAIL, "not the passphrase")).andReturn().getResponse();
    when(accounts.findByLoginEmail(EMAIL)).thenReturn(Optional.of(lockedAccount()));
    MockHttpServletResponse locked = mvc.perform(login(EMAIL, PASSWORD)).andReturn().getResponse();

    for (MockHttpServletResponse response : List.of(unknown, wrong, locked)) {
      assertThat(response.getStatus()).isEqualTo(401);
      assertThat(response.getHeaders(HttpHeaders.SET_COOKIE)).isEmpty();
    }
    assertThat(unknown.getContentAsByteArray())
        .isEqualTo(wrong.getContentAsByteArray())
        .isEqualTo(locked.getContentAsByteArray());
    assertThat(json.readTree(wrong.getContentAsString()).get("error").get("code").asText())
        .isEqualTo("AUTH_INVALID_CREDENTIALS");
    verify(writeSessions, never()).openSession(any(), any(), any(), any());
  }

  @Test
  @Tag("AC-S1-F02-011-08")
  void aLockedAccountsCounterAndLockAreLeftAlone() throws Exception {
    when(accounts.findByLoginEmail(EMAIL)).thenReturn(Optional.of(lockedAccount()));
    mvc.perform(login(EMAIL, "not the passphrase")).andReturn();
    mvc.perform(login(EMAIL, PASSWORD)).andReturn();
    verify(writeAccounts, never()).recordFailedSignIn(any(), any());
    verify(writeAccounts, never()).lockForSignIn(any());
  }

  @Test
  @Tag("AC-S1-F02-011-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-27")
  void aCorrectPasswordOnAnInactiveOrRoleLessAccountIsNotEligible() throws Exception {
    for (SignInAccount state :
        List.of(
            new SignInAccount(false, null, 1, account.passwordHash()),
            new SignInAccount(true, null, 0, account.passwordHash()))) {
      when(writeAccounts.lockForSignIn(account.id())).thenReturn(Optional.of(state));
      MockHttpServletResponse response =
          mvc.perform(login(EMAIL, PASSWORD)).andReturn().getResponse();
      assertThat(response.getStatus()).as(state.toString()).isEqualTo(403);
      assertThat(json.readTree(response.getContentAsString()).get("error").get("code").asText())
          .isEqualTo("ACCOUNT_NOT_ELIGIBLE");
      assertThat(response.getHeaders(HttpHeaders.SET_COOKIE)).isEmpty();
    }
    verify(writeSessions, never()).openSession(any(), any(), any(), any());
    verify(writeAccounts, never()).recordSuccessfulSignIn(any());
  }

  @Test
  @Tag("AC-S1-F02-011-02")
  void missingOrForgedFieldsAreValidationFailed() throws Exception {
    for (String body :
        List.of(
            "{\"password\":\"x\"}",
            "{\"email\":\"" + EMAIL + "\"}",
            "{\"email\":\"" + EMAIL + "\",\"password\":\"" + "p".repeat(65) + "\"}",
            "{\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\",\"roles\":[\"X\"]}")) {
      MockHttpServletResponse response =
          mvc.perform(
                  post("/api/auth/login")
                      .with(csrf())
                      .contentType(MediaType.APPLICATION_JSON)
                      .content(body))
              .andReturn()
              .getResponse();
      assertThat(response.getStatus()).as(body).isEqualTo(400);
      assertThat(response.getContentAsString()).contains("\"code\":\"VALIDATION_FAILED\"");
    }
    verify(writeAccounts, never()).recordFailedSignIn(any(), any());
  }

  @Test
  @Tag("AC-S1-F02-003-07")
  void withoutACsrfTokenSignInIsCsrfInvalid() throws Exception {
    MockHttpServletResponse response =
        mvc.perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(Map.of("email", EMAIL, "password", PASSWORD))))
            .andReturn()
            .getResponse();
    assertThat(response.getStatus()).isEqualTo(403);
    assertThat(response.getContentAsString()).contains("\"code\":\"CSRF_INVALID\"");
    verify(accounts, never()).findByLoginEmail(any());
  }

  // helpers ---------------------------------------------------------------------------------------

  private UserAccount lockedAccount() {
    return new UserAccount(
        account.id(),
        account.loginEmail(),
        account.classification(),
        account.fullName(),
        account.passwordHash(),
        account.mustChangePassword(),
        account.passwordChangedAt(),
        account.failedLoginCount(),
        Instant.now().plus(Duration.ofMinutes(10)),
        account.active(),
        account.deactivatedAt(),
        account.createdAt(),
        account.createdBy(),
        account.updatedAt(),
        account.updatedBy(),
        account.version());
  }

  private MockHttpServletRequestBuilder login(String email, String password) throws Exception {
    return post("/api/auth/login")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content(json.writeValueAsString(Map.of("email", email, "password", password)));
  }

  private static String cookie(List<String> setCookies, String name) {
    return setCookies.stream()
        .filter(c -> c.startsWith(name + "="))
        .findFirst()
        .orElseThrow(() -> new AssertionError("no " + name + " cookie in " + setCookies));
  }

  private static String value(String setCookie) {
    return setCookie.substring(setCookie.indexOf('=') + 1, setCookie.indexOf(';'));
  }
}
