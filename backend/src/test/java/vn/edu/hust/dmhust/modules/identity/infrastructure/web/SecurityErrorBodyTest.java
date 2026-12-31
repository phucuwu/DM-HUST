package vn.edu.hust.dmhust.modules.identity.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.identity.api.AccountController;
import vn.edu.hust.dmhust.modules.identity.api.MeController;
import vn.edu.hust.dmhust.modules.identity.application.account.AccountViewResult;
import vn.edu.hust.dmhust.modules.identity.application.account.ManageAccountHandler;
import vn.edu.hust.dmhust.modules.identity.application.account.ReadAccountHandler;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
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
 * AC-S1-F02-005-07: 401 and 403 bodies are the agreed envelope and reveal nothing;
 * AC-S1-F02-002-18: only a DMS access token in the {@code access_token} cookie authenticates.
 */
@WebMvcTest(
    controllers = {MeController.class, AccountController.class},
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
class SecurityErrorBodyTest {

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired DmsJwtCodec codec;

  @MockitoBean ManageSessionHandler manageSessions;
  @MockitoBean ReadSessionHandler readSessions;
  @MockitoBean ReadAccountHandler readAccounts;
  @MockitoBean ManageAccountHandler manageAccounts;
  @MockitoBean vn.edu.hust.dmhust.modules.identity.contract.Permissions permissions;

  @Test
  @Tag("AC-S1-F02-005-07")
  void unauthenticatedAndForbiddenBodiesAreTheEnvelopeAndRevealNothing() throws Exception {
    UUID account = UUID.randomUUID();
    UUID session = UUID.randomUUID();
    when(manageSessions.authenticate(any(), any()))
        .thenReturn(
            Optional.of(
                new CurrentAccount(
                    account,
                    session,
                    Classification.STAFF,
                    Set.of(RoleCode.FINANCE_STAFF),
                    false)));
    when(manageAccounts.resetPassword(any(), any()))
        .thenThrow(IdentityErrorCode.FORBIDDEN.toException());
    Cookie cookie = new Cookie(AuthCookies.ACCESS, codec.encode(account, session));

    check(mvc.perform(get("/api/me")).andReturn().getResponse(), 401, "AUTH_REQUIRED");
    check(
        mvc.perform(post("/api/me/password").cookie(cookie)).andReturn().getResponse(),
        403,
        "CSRF_INVALID");
    check(
        mvc.perform(
                post("/api/accounts/" + UUID.randomUUID() + "/password-reset")
                    .with(
                        org.springframework.security.test.web.servlet.request
                            .SecurityMockMvcRequestPostProcessors.csrf())
                    .cookie(cookie))
            .andReturn()
            .getResponse(),
        403,
        "FORBIDDEN");
  }

  @Test
  @Tag("AC-S1-F02-002-18")
  void onlyADmsTokenInTheAccessCookieAuthenticates() throws Exception {
    UUID account = UUID.randomUUID();
    UUID session = UUID.randomUUID();
    when(manageSessions.authenticate(any(), any()))
        .thenReturn(
            Optional.of(
                new CurrentAccount(
                    account,
                    session,
                    Classification.STAFF,
                    Set.of(RoleCode.FINANCE_STAFF),
                    false)));
    when(readAccounts.describe(any(CurrentAccount.class)))
        .thenReturn(
            new AccountViewResult(
                account,
                "finance@example.test",
                vn.edu.hust.dmhust.modules.identity.domain.Classification.STAFF,
                "Finance",
                List.of("FINANCE_STAFF"),
                false,
                null));
    String dms = codec.encode(account, session);

    for (MockHttpServletRequestBuilder request :
        List.of(
            get("/api/me").cookie(new Cookie(AuthCookies.ACCESS, googleStyleToken())),
            get("/api/me").cookie(new Cookie(AuthCookies.ACCESS, selfSigned(account, session))),
            get("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + dms),
            get("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + googleStyleToken()))) {
      check(mvc.perform(request).andReturn().getResponse(), 401, "AUTH_REQUIRED");
    }
    assertThat(
            mvc.perform(get("/api/me").cookie(new Cookie(AuthCookies.ACCESS, dms)))
                .andReturn()
                .getResponse()
                .getStatus())
        .as("the same DMS token in the cookie works")
        .isEqualTo(200);
  }

  private void check(MockHttpServletResponse response, int status, String code) throws Exception {
    assertThat(response.getStatus()).isEqualTo(status);
    String body = response.getContentAsString();
    JsonNode root = json.readTree(body);
    assertThat(root.get("success").asBoolean()).isFalse();
    assertThat(root.get("data").isNull()).isTrue();
    assertThat(root.get("error").get("code").asText()).isEqualTo(code);
    assertThat(root.get("error").get("message").asText()).isNotBlank();
    assertThat(body)
        .doesNotContainIgnoringCase("exception")
        .doesNotContain("\tat ")
        .doesNotContainIgnoringCase("select ")
        .doesNotContain("vn.edu.hust")
        .doesNotContainPattern("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
        .doesNotContain("eyJ");
  }

  /** An RS256 token shaped like a Google ID token, signed by a key DMS never trusts. */
  private static String googleStyleToken() throws Exception {
    RSAKey key = new RSAKeyGenerator(2048).keyID("google-like").generate();
    SignedJWT jwt =
        new SignedJWT(
            new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(),
            new JWTClaimsSet.Builder()
                .issuer("https://accounts.google.com")
                .subject("1234567890")
                .audience("client-id")
                .claim("email", "someone@gmail.com")
                .issueTime(new Date())
                .expirationTime(Date.from(Instant.now().plusSeconds(600)))
                .build());
    jwt.sign(new RSASSASigner(key));
    return jwt.serialize();
  }

  /** A DMS-shaped HS256 token signed with a key of the caller's own. */
  private static String selfSigned(UUID account, UUID session) throws Exception {
    byte[] key = Base64.getDecoder().decode(TestKeys.randomJwtKey());
    SignedJWT jwt =
        new SignedJWT(
            new JWSHeader.Builder(JWSAlgorithm.HS256)
                .keyID("k-forged")
                .type(JOSEObjectType.JWT)
                .build(),
            new JWTClaimsSet.Builder()
                .issuer("dms")
                .subject(account.toString())
                .claim("sid", session.toString())
                .issueTime(new Date())
                .expirationTime(Date.from(Instant.now().plusSeconds(600)))
                .jwtID(UUID.randomUUID().toString())
                .build());
    jwt.sign(new MACSigner(key));
    return jwt.serialize();
  }
}
