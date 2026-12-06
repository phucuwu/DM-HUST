package vn.edu.hust.dmhust.modules.identity.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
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
import vn.edu.hust.dmhust.modules.identity.application.account.CredentialDelivery;
import vn.edu.hust.dmhust.modules.identity.application.account.ManageAccountHandler;
import vn.edu.hust.dmhust.modules.identity.application.account.ReadAccountHandler;
import vn.edu.hust.dmhust.modules.identity.application.audit.IdentityAuditEvents;
import vn.edu.hust.dmhust.modules.identity.application.auth.TemporaryPasswordGenerator;
import vn.edu.hust.dmhust.modules.identity.application.port.read.AccountReadRepository;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.application.session.ReadSessionHandler;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.identity.domain.UserAccount;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountActionLinkWriteRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountWriteRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.DuplicateAccountEmailException;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.AuthCookies;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.IdentitySecurityConfig;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.PasswordHashingConfig;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.RegistrationConfig;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.SecurityContextIdentityQueries;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.audit.AuditedOperations;
import vn.edu.hust.dmhust.platform.ratelimit.RateLimiter;
import vn.edu.hust.dmhust.platform.security.PlatformSecurityConfig;
import vn.edu.hust.dmhust.platform.time.TimeConfig;
import vn.edu.hust.dmhust.support.TestKeys;

/**
 * {@code POST /api/auth/register} through the real security chain and controller, with the
 * repositories mocked (contracts/identity-api.yaml operation {@code register}). The database side
 * is {@code RegistrationIT}.
 */
@WebMvcTest(
    controllers = AuthController.class,
    properties = {
      "DMS_JWT_SIGNING_KEY=" + TestKeys.JWT_SIGNING_KEY,
      "DMS_RATE_LIMIT_KEY=" + TestKeys.JWT_SIGNING_KEY,
      "dms.registration.rate-limit=1000"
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
  ManageAccountHandler.class
})
class RegistrationWebTest {

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;

  @MockitoBean AccountWriteRepository accounts;
  @MockitoBean SessionWriteRepository sessions;
  @MockitoBean Permissions permissions;
  @MockitoBean TemporaryPasswordGenerator generator;
  @MockitoBean AuditRecorder audit;
  @MockitoBean AuditedOperations audited;
  @MockitoBean PlatformTransactionManager transactions;
  @MockitoBean ManageSessionHandler manageSessions;
  @MockitoBean ReadSessionHandler readSessions;
  @MockitoBean ReadAccountHandler readAccounts;
  @MockitoBean AccountReadRepository accountReads;
  @MockitoBean AccountActionLinkWriteRepository links;
  @MockitoBean RateLimiter limiter;
  @MockitoBean CredentialDelivery delivery;

  @BeforeEach
  void saveReturnsItsArgument() {
    when(transactions.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
    when(accounts.register(any())).thenAnswer(call -> call.getArgument(0));
  }

  @Test
  @Tag("AC-S1-F02-010-01")
  @Tag("AC-S1-F02-010-09")
  @Tag("BR-AUTH-58")
  @Tag("BR-AUTH-61")
  @Tag("BR-AUTH-93")
  @Tag("BR-AUTH-96")
  void aValidRegistrationIs201WithAnAccountSummaryAndNoSession() throws Exception {
    MockHttpServletResponse response =
        mvc.perform(
                register(
                    "{\"email\":\"new.student@example.edu.vn\",\"password\":\"correct horse\"}"))
            .andReturn()
            .getResponse();

    assertThat(response.getStatus()).isEqualTo(201);
    JsonNode body = json.readTree(response.getContentAsString());
    assertThat(body.get("success").asBoolean()).isTrue();
    JsonNode data = body.get("data");
    assertThat(data.get("accountId").asText()).isNotBlank();
    assertThat(data.get("email").asText()).isEqualTo("new.student@example.edu.vn");
    assertThat(data.get("classification").asText()).isEqualTo("STUDENT");
    assertThat(fieldNames(data)).containsExactlyInAnyOrder("accountId", "email", "classification");
    assertThat(response.getCookie(AuthCookies.ACCESS)).as("no session is opened").isNull();
    assertThat(response.getCookie(AuthCookies.REFRESH)).isNull();
    assertThat(response.getContentAsString())
        .doesNotContain("correct horse")
        .doesNotContain("argon2");
  }

  @Test
  @Tag("AC-S1-F02-010-06")
  void anyEmailDomainIsAccepted() throws Exception {
    for (String email : List.of("someone@gmail.com", "x@outlook.com.vn", "a@sis.hust.edu.vn")) {
      assertThat(status(register(body(email, "a long passphrase")))).as(email).isEqualTo(201);
    }
  }

  @Test
  @Tag("AC-S1-F02-010-05")
  @Tag("BR-AUTH-141")
  void aMissingOrMalformedEmailOrAMissingPasswordIsValidationFailed() throws Exception {
    for (String request :
        List.of(
            "{\"password\":\"a long passphrase\"}",
            "{\"email\":\"\",\"password\":\"a long passphrase\"}",
            "{\"email\":\"not-an-email\",\"password\":\"a long passphrase\"}",
            "{\"email\":\"two@@example.com\",\"password\":\"a long passphrase\"}",
            "{\"email\":\"" + "a".repeat(250) + "@x.vn\",\"password\":\"a long passphrase\"}",
            "{\"email\":\"someone@example.com\"}",
            "{\"email\":\"someone@example.com\",\"password\":null}",
            "not json")) {
      assertValidationFailed(request);
    }
    verify(accounts, never()).saveAndFlush(any());
  }

  @Test
  @Tag("AC-S1-F02-010-03")
  void aPasswordOutsideEightToSixtyFourCharactersOrACommonOneIsRefused() throws Exception {
    assertValidationFailed(body("short@example.com", "1234567"));
    assertValidationFailed(body("long@example.com", "x".repeat(65)));
    assertValidationFailed(body("common@example.com", "iloveyou"));
    verify(accounts, never()).saveAndFlush(any());

    assertThat(status(register(body("plain@example.com", "lowercaseonly"))))
        .as("no character-class rule")
        .isEqualTo(201);
    assertThat(status(register(body("edge8@example.com", "qzvmtrkw")))).isEqualTo(201);
    assertThat(status(register(body("edge64@example.com", "y".repeat(64))))).isEqualTo(201);
  }

  @Test
  @Tag("AC-S1-F02-010-04")
  @Tag("BR-AUTH-58")
  @Tag("BR-AUTH-60")
  void aRequestThatSetsClassificationRolesOrStatusIsRefused() throws Exception {
    for (String forged :
        List.of(
            "\"classification\":\"STAFF\"",
            "\"roles\":[\"SYSTEM_ADMINISTRATOR\"]",
            "\"status\":\"ACTIVE\"",
            "\"profileStatus\":\"APPROVED\"")) {
      String request =
          "{\"email\":\"forged@example.com\",\"password\":\"a long passphrase\"," + forged + "}";
      JsonNode error = assertValidationFailed(request);
      String field = forged.substring(1, forged.indexOf('"', 1));
      assertThat(error.get("details").toString()).contains("\"field\":\"" + field + "\"");
    }
    verify(accounts, never()).saveAndFlush(any());
  }

  @Test
  @Tag("AC-S1-F02-010-08")
  void anEmailAlreadyInUseIsAConflictThatSaysSo() throws Exception {
    when(accounts.register(any(UserAccount.class)))
        .thenThrow(
            new DuplicateAccountEmailException(
                new DataIntegrityViolationException(
                    "duplicate",
                    new ConstraintViolationException(
                        "duplicate",
                        new SQLException("duplicate key", "23505"),
                        "ux_user_account_login_email"))));

    MockHttpServletResponse response =
        mvc.perform(register(body("taken@example.com", "a long passphrase")))
            .andReturn()
            .getResponse();

    assertThat(response.getStatus()).isEqualTo(409);
    JsonNode error = json.readTree(response.getContentAsString()).get("error");
    assertThat(error.get("code").asText()).isEqualTo("EMAIL_ALREADY_USED");
    assertThat(error.get("message").asText()).containsIgnoringCase("email").contains("already");
    verify(accounts, never()).saveRole(any());
    verify(audit, never()).record(any());
  }

  @Test
  @Tag("AC-S1-F02-003-07")
  void withoutACsrfTokenRegistrationIsCsrfInvalid() throws Exception {
    MockHttpServletResponse response =
        mvc.perform(
                post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(body("csrf@example.com", "a long passphrase")))
            .andReturn()
            .getResponse();
    assertThat(response.getStatus()).isEqualTo(403);
    assertThat(response.getContentAsString()).contains("\"code\":\"CSRF_INVALID\"");
    verify(accounts, never()).saveAndFlush(any());
  }

  // helpers ---------------------------------------------------------------------------------------

  private JsonNode assertValidationFailed(String request) throws Exception {
    MockHttpServletResponse response = mvc.perform(register(request)).andReturn().getResponse();
    assertThat(response.getStatus()).as(request).isEqualTo(400);
    JsonNode error = json.readTree(response.getContentAsString()).get("error");
    assertThat(error.get("code").asText()).as(request).isEqualTo("VALIDATION_FAILED");
    return error;
  }

  private static MockHttpServletRequestBuilder register(String content) {
    return post("/api/auth/register")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content(content);
  }

  private String body(String email, String password) throws Exception {
    return json.writeValueAsString(Map.of("email", email, "password", password));
  }

  private int status(MockHttpServletRequestBuilder request) throws Exception {
    return mvc.perform(request).andReturn().getResponse().getStatus();
  }

  private static List<String> fieldNames(JsonNode node) {
    List<String> names = new java.util.ArrayList<>();
    node.propertyNames().forEach(names::add);
    return names;
  }
}
