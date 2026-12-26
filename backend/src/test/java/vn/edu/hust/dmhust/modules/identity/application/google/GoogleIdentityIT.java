package vn.edu.hust.dmhust.modules.identity.application.google;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import jakarta.servlet.http.Cookie;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.dmhust.support.TestSessions;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * S2-F12 slice S10: linking a Google identity and signing in with it. The production adapter {@code
 * GoogleOidcClient} runs unchanged against a local identity provider that serves a token endpoint
 * and a JWKS signed with a test key; Google itself is never called (research R-18).
 */
@AutoConfigureMockMvc
class GoogleIdentityIT extends PostgresIT {

  private static final String CLIENT_ID = "dms-test-client";
  private static final String ISSUER = "https://accounts.google.com";
  private static final String FRONTEND = "https://dms.example.test";
  private static final String CODE = "the-one-code";

  private static final RSAKey KEY = key("idp-key");
  private static final RSAKey OTHER_KEY = key("other-key");
  private static final AtomicReference<String> NEXT_TOKEN = new AtomicReference<>();
  private static final AtomicInteger TOKEN_STATUS = new AtomicInteger(200);
  private static final HttpServer IDP = identityProvider();

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired JdbcTemplate jdbc;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;

  private TestSessions sessions;
  private IdentityFixtures fixtures;

  @DynamicPropertySource
  static void google(DynamicPropertyRegistry registry) {
    String base = "http://127.0.0.1:" + IDP.getAddress().getPort();
    registry.add("DMS_GOOGLE_CLIENT_ID", () -> CLIENT_ID);
    registry.add("DMS_GOOGLE_CLIENT_SECRET", () -> "dms-test-secret");
    registry.add("DMS_GOOGLE_REDIRECT_URI", () -> "http://localhost/api/auth/google/callback");
    registry.add("DMS_GOOGLE_AUTHORIZATION_URI", () -> "https://accounts.example.test/auth");
    registry.add("DMS_GOOGLE_TOKEN_URI", () -> base + "/token");
    registry.add("DMS_GOOGLE_JWKS_URI", () -> base + "/certs");
    registry.add("DMS_FRONTEND_BASE_URL", () -> FRONTEND);
  }

  @AfterAll
  static void stop() {
    IDP.stop(0);
  }

  @BeforeEach
  void reset() {
    sessions = new TestSessions(jdbc, signIn, codec);
    fixtures = new IdentityFixtures(jdbc);
    TOKEN_STATUS.set(200);
    NEXT_TOKEN.set(null);
  }

  @Test
  @Tag("AC-S2-F12-006-01")
  @Tag("AC-S2-F12-012-02")
  @Tag("BR-AUTH-177")
  void theOwnerLinksAnIdentityByIssuerAndSubjectAndNoAccountIsCreated() throws Exception {
    Session owner = sessions.staff("google-owner", RoleCode.FINANCE_STAFF);
    // BR-AUTH-177: only a signed-in owner starts a link.
    assertThat(
            mvc.perform(post("/api/me/google-identity/link-requests").with(csrf()))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(401);
    String otherEmail = emailOf(sessions.staff("google-email", RoleCode.FINANCE_STAFF).accountId());
    long accounts = count("SELECT count(*) FROM user_account");
    String subject = subject();

    Started started = startLink(owner);
    // The Google email names another account; it plays no part (BR-AUTH-177).
    MockHttpServletResponse done =
        callback(started, token(started.nonce(), subject, CLIENT_ID, ISSUER, 300, KEY, otherEmail));

    assertThat(outcome(done)).isEqualTo("linked");
    assertThat(
            jdbc.queryForObject(
                "SELECT issuer || ' ' || subject FROM google_identity WHERE account_id = ?",
                String.class,
                owner.accountId()))
        .isEqualTo(ISSUER + " " + subject);
    assertThat(count("SELECT count(*) FROM user_account")).isEqualTo(accounts);
    assertThat(
            count(
                "SELECT count(*) FROM audit_event WHERE event_type = 'GOOGLE_IDENTITY_LINKED'"
                    + " AND target_id = '"
                    + owner.accountId()
                    + "'"))
        .isEqualTo(1);
    // AC-S2-F12-012-02: the link is audited with its actor and new value, and no authorization
    // code, state, nonce or browser binding reaches the audit row.
    java.util.Map<String, Object> linked =
        jdbc.queryForMap(
            "SELECT actor_account_id, outcome, coalesce(old_values::text, '') AS old,"
                + " new_values::text AS new FROM audit_event"
                + " WHERE event_type = 'GOOGLE_IDENTITY_LINKED' AND target_id = ?",
            owner.accountId().toString());
    assertThat(linked.get("actor_account_id")).isEqualTo(owner.accountId());
    assertThat(linked.get("outcome")).isEqualTo("SUCCESS");
    assertThat((String) linked.get("new")).contains(ISSUER).contains("linkedAt");
    for (String secret : new String[] {CODE, started.state(), started.nonce(), started.binding()}) {
      assertThat(linked.get("old") + " " + linked.get("new")).doesNotContain(secret);
    }
    assertThat(done.getHeader(HttpHeaders.LOCATION)).doesNotContain(CODE).doesNotContain("state");
    String status =
        mvc.perform(get("/api/me/google-identity").cookie(owner.cookie()))
            .andReturn()
            .getResponse()
            .getContentAsString();
    assertThat(status).contains("\"linked\":true").doesNotContain(subject);
  }

  @Test
  @Tag("AC-S2-F12-006-02")
  @Tag("BR-AUTH-72")
  @Tag("BR-AUTH-178")
  @Tag("BR-AUTH-179")
  void aSecondLinkOrAnIdentityLinkedElsewhereIsRefusedAndNothingCanRemoveALink() throws Exception {
    Session first = sessions.staff("google-first", RoleCode.FINANCE_STAFF);
    String subject = subject();
    Started started = startLink(first);
    assertThat(outcome(callback(started, valid(started, subject)))).isEqualTo("linked");

    MockHttpServletResponse again =
        mvc.perform(
                post("/api/me/google-identity/link-requests").with(csrf()).cookie(first.cookie()))
            .andReturn()
            .getResponse();
    assertThat(again.getStatus()).isEqualTo(409);
    assertThat(again.getContentAsString()).contains("GOOGLE_ALREADY_LINKED");

    fixtures.deactivate(first.accountId());
    Session second = sessions.staff("google-second", RoleCode.FINANCE_STAFF);
    Started other = startLink(second);
    MockHttpServletResponse taken = callback(other, valid(other, subject));
    assertThat(outcome(taken)).isEqualTo("failed");
    assertThat(reason(taken)).isEqualTo("IDENTITY_IN_USE");
    assertThat(
            jdbc.queryForList(
                "SELECT account_id FROM google_identity WHERE subject = ?", UUID.class, subject))
        .containsExactly(first.accountId());
    assertThat(
            count(
                "SELECT count(*) FROM google_identity WHERE account_id = '"
                    + second.accountId()
                    + "'"))
        .isZero();

    for (MockHttpServletRequestBuilder removal :
        List.of(
            delete("/api/me/google-identity").with(csrf()),
            post("/api/me/google-identity").with(csrf()))) {
      assertThat(mvc.perform(removal.cookie(second.cookie())).andReturn().getResponse().getStatus())
          .isIn(404, 405);
    }
  }

  @Test
  @Tag("AC-S2-F12-006-03")
  @Tag("BR-AUTH-76")
  @Tag("BR-AUTH-180")
  void everyGoogleFailureLeavesTheAccountAndItsSessionsUnchanged() throws Exception {
    Session owner = sessions.staff("google-failures", RoleCode.FINANCE_STAFF);
    long sessionsBefore = openSessions(owner.accountId());
    String subject = subject();

    Started cancelled = startLink(owner);
    assertThat(reason(returnFromGoogle(cancelled, "&error=access_denied", cancelled.binding())))
        .isEqualTo("CANCELLED");
    Started wrongNonce = startLink(owner);
    assertThat(
            reason(
                callback(
                    wrongNonce, token("other-nonce", subject, CLIENT_ID, ISSUER, 300, KEY, null))))
        .isEqualTo("GOOGLE_FAILED");
    Started wrongAudience = startLink(owner);
    assertThat(
            reason(
                callback(
                    wrongAudience,
                    token(wrongAudience.nonce(), subject, "someone-else", ISSUER, 300, KEY, null))))
        .isEqualTo("GOOGLE_FAILED");
    Started wrongIssuer = startLink(owner);
    assertThat(
            reason(
                callback(
                    wrongIssuer,
                    token(
                        wrongIssuer.nonce(),
                        subject,
                        CLIENT_ID,
                        "https://evil.example",
                        300,
                        KEY,
                        null))))
        .isEqualTo("GOOGLE_FAILED");
    Started expired = startLink(owner);
    assertThat(
            reason(
                callback(
                    expired, token(expired.nonce(), subject, CLIENT_ID, ISSUER, -120, KEY, null))))
        .isEqualTo("GOOGLE_FAILED");
    Started forged = startLink(owner);
    assertThat(
            reason(
                callback(
                    forged,
                    token(forged.nonce(), subject, CLIENT_ID, ISSUER, 300, OTHER_KEY, null))))
        .isEqualTo("GOOGLE_FAILED");
    Started refused = startLink(owner);
    TOKEN_STATUS.set(400);
    assertThat(reason(callback(refused, valid(refused, subject)))).isEqualTo("GOOGLE_FAILED");
    TOKEN_STATUS.set(200);
    Started otherBrowser = startLink(owner);
    NEXT_TOKEN.set(valid(otherBrowser, subject));
    assertThat(reason(returnFromGoogle(otherBrowser, "&code=" + CODE, "not-this-browser")))
        .isEqualTo("REQUEST_INVALID");
    Started replayed = startLink(owner);
    callback(replayed, token(replayed.nonce(), subject, "someone-else", ISSUER, 300, KEY, null));
    assertThat(reason(callback(replayed, valid(replayed, subject)))).isEqualTo("REQUEST_INVALID");
    Started signInFailure = startSignIn();
    assertThat(
            reason(
                callback(
                    signInFailure,
                    token(
                        signInFailure.nonce(), subject, CLIENT_ID, ISSUER, 300, OTHER_KEY, null))))
        .isEqualTo("GOOGLE_FAILED");

    assertThat(
            count(
                "SELECT count(*) FROM google_identity WHERE account_id = '"
                    + owner.accountId()
                    + "'"))
        .isZero();
    assertThat(openSessions(owner.accountId())).isEqualTo(sessionsBefore);
    assertThat(
            mvc.perform(get("/api/me").cookie(owner.cookie()))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(200);
    assertThat(signIn.signIn(emailOf(owner.accountId()), TestSessions.PASSWORD)).isNotNull();
  }

  @Test
  @Tag("AC-S2-F12-006-02")
  @Tag("AC-S2-F12-006-04")
  void bothGoogleIssuerSpellingsAreOneIdentity() throws Exception {
    Session owner = sessions.staff("google-spelling", RoleCode.FINANCE_STAFF);
    String subject = subject();
    Started link = startLink(owner);
    MockHttpServletResponse linked =
        callback(
            link, token(link.nonce(), subject, CLIENT_ID, "accounts.google.com", 300, KEY, null));
    assertThat(outcome(linked)).isEqualTo("linked");
    assertThat(
            jdbc.queryForObject(
                "SELECT issuer FROM google_identity WHERE account_id = ?",
                String.class,
                owner.accountId()))
        .isEqualTo(ISSUER);

    Started signIn = startSignIn();
    assertThat(outcome(callback(signIn, valid(signIn, subject)))).isEqualTo("signed-in");

    Session other = sessions.staff("google-spelling-other", RoleCode.FINANCE_STAFF);
    Started second = startLink(other);
    MockHttpServletResponse taken =
        callback(
            second,
            token(second.nonce(), subject, CLIENT_ID, "accounts.google.com", 300, KEY, null));
    assertThat(reason(taken)).isEqualTo("IDENTITY_IN_USE");
  }

  @Test
  @Tag("AC-S2-F12-006-02")
  void aLinkStoredUnderTheShortSpellingStillMatchesTheCanonicalOne() throws Exception {
    Session owner = sessions.staff("google-legacy", RoleCode.FINANCE_STAFF);
    String subject = subject();
    jdbc.update(
        "INSERT INTO google_identity (account_id, issuer, subject, linked_at)"
            + " VALUES (?, 'accounts.google.com', ?, now())",
        owner.accountId(),
        subject);

    Started signIn = startSignIn();
    assertThat(outcome(callback(signIn, valid(signIn, subject)))).isEqualTo("signed-in");
    Session other = sessions.staff("google-legacy-other", RoleCode.FINANCE_STAFF);
    Started second = startLink(other);
    assertThat(reason(callback(second, valid(second, subject)))).isEqualTo("IDENTITY_IN_USE");
  }

  @Test
  @Tag("AC-S2-F12-006-04")
  @Tag("BR-AUTH-27")
  void aLinkedIdentitySignsInOnlyAnEligibleAccountAndNoAccountIsMatchedByEmail() throws Exception {
    Session owner = sessions.staff("google-signin", RoleCode.FINANCE_STAFF);
    String subject = subject();
    Started link = startLink(owner);
    assertThat(outcome(callback(link, valid(link, subject)))).isEqualTo("linked");
    long before = openSessions(owner.accountId());

    Started started = startSignIn();
    MockHttpServletResponse done = callback(started, valid(started, subject));

    assertThat(outcome(done)).isEqualTo("signed-in");
    assertThat(openSessions(owner.accountId())).isEqualTo(before + 1);
    Cookie access = cookie(done, "access_token");
    assertThat(access).isNotNull();
    assertThat(
            mvc.perform(get("/api/me").cookie(access))
                .andReturn()
                .getResponse()
                .getContentAsString())
        .contains(owner.accountId().toString());

    long accounts = count("SELECT count(*) FROM user_account");
    Started stranger = startSignIn();
    MockHttpServletResponse unlinked =
        callback(
            stranger,
            token(
                stranger.nonce(),
                subject(),
                CLIENT_ID,
                ISSUER,
                300,
                KEY,
                emailOf(owner.accountId())));
    assertThat(reason(unlinked)).isEqualTo("NOT_LINKED");
    assertThat(cookie(unlinked, "access_token")).isNull();
    assertThat(count("SELECT count(*) FROM user_account")).isEqualTo(accounts);

    fixtures.deactivate(owner.accountId());
    Started inactive = startSignIn();
    MockHttpServletResponse refused = callback(inactive, valid(inactive, subject));
    assertThat(reason(refused)).isEqualTo("NOT_ELIGIBLE");
    assertThat(cookie(refused, "access_token")).isNull();
  }

  @Test
  @Tag("AC-S2-F12-006-04")
  void theTemporaryPasswordGateAppliesAfterGoogleSignIn() throws Exception {
    String email = IdentityFixtures.email("google-must-change");
    UUID account = fixtures.staff(email, TestSessions.PASSWORD, true, RoleCode.FINANCE_STAFF);
    String subject = subject();
    jdbc.update(
        "INSERT INTO google_identity (account_id, issuer, subject, linked_at) VALUES (?, ?, ?, now())",
        account,
        ISSUER,
        subject);

    Started started = startSignIn();
    MockHttpServletResponse done = callback(started, valid(started, subject));

    assertThat(outcome(done)).isEqualTo("signed-in");
    Cookie access = cookie(done, "access_token");
    // The session exists, but the forced password change gate answers every other route first,
    // exactly as after a password sign-in with a temporary password.
    assertThat(access).isNotNull();
    MockHttpServletResponse gated =
        mvc.perform(get("/api/me").cookie(access)).andReturn().getResponse();
    assertThat(gated.getStatus()).isEqualTo(403);
    assertThat(gated.getContentAsString()).contains("PASSWORD_CHANGE_REQUIRED");

    jdbc.update(
        "UPDATE user_account SET temporary_password_expires_at = now() - interval '1 minute'"
            + " WHERE id = ?",
        account);
    Started expired = startSignIn();
    assertThat(reason(callback(expired, valid(expired, subject)))).isEqualTo("NOT_ELIGIBLE");
  }

  @Test
  @Tag("AC-S2-F12-006-01")
  @Tag("AC-S2-F12-006-02")
  @Tag("BR-AUTH-154")
  @Tag("BR-AUTH-155")
  void aLinkedIdentityStaysUnchangedThroughEveryAdministrativeOperation() throws Exception {
    Session owner = sessions.staff("google-kept", RoleCode.FINANCE_STAFF);
    Session admin = sessions.staff("google-kept-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    String subject = subject();
    Started link = startLink(owner);
    assertThat(outcome(callback(link, valid(link, subject)))).isEqualTo("linked");
    String before = linkOf(owner.accountId());

    assertThat(
            adminWrite(
                    put("/api/staff-accounts/" + owner.accountId() + "/roles"),
                    admin,
                    "{\"roles\":[\"ACCOMMODATION_STAFF\"],\"reason\":\"Moved\"}")
                .getStatus())
        .isEqualTo(200);
    assertThat(
            adminWrite(
                    post("/api/accounts/" + owner.accountId() + "/deactivate"),
                    admin,
                    "{\"reason\":\"Leaves\"}")
                .getStatus())
        .isEqualTo(200);
    assertThat(
            adminWrite(
                    post("/api/accounts/" + owner.accountId() + "/reactivate"),
                    admin,
                    "{\"reason\":\"Returns\"}")
                .getStatus())
        .isEqualTo(200);
    // No administrator operation removes or replaces a link (BR-AUTH-155).
    for (MockHttpServletRequestBuilder removal :
        List.of(
            delete("/api/accounts/" + owner.accountId() + "/google-identity"),
            post("/api/accounts/" + owner.accountId() + "/google-identity"),
            delete("/api/staff-accounts/" + owner.accountId() + "/google-identity"))) {
      assertThat(adminWrite(removal, admin, "{}").getStatus()).isIn(404, 405);
    }

    assertThat(linkOf(owner.accountId())).isEqualTo(before);
    Started signIn = startSignIn();
    assertThat(outcome(callback(signIn, valid(signIn, subject)))).isEqualTo("signed-in");
  }

  @Test
  @Tag("AC-S2-F12-006-03")
  @Tag("BR-AUTH-76")
  @Tag("BR-AUTH-180")
  void aFailedGoogleSignInOfALinkedIdentityOpensNoSessionAndLeavesPasswordSignIn()
      throws Exception {
    Session owner = sessions.staff("google-failed-sign-in", RoleCode.FINANCE_STAFF);
    String subject = subject();
    Started link = startLink(owner);
    assertThat(outcome(callback(link, valid(link, subject)))).isEqualTo("linked");
    String linked = linkOf(owner.accountId());
    long sessionsBefore = openSessions(owner.accountId());

    Started forged = startSignIn();
    MockHttpServletResponse forgedDone =
        callback(forged, token(forged.nonce(), subject, CLIENT_ID, ISSUER, 300, OTHER_KEY, null));
    Started audience = startSignIn();
    MockHttpServletResponse audienceDone =
        callback(
            audience, token(audience.nonce(), subject, "someone-else", ISSUER, 300, KEY, null));
    Started expired = startSignIn();
    MockHttpServletResponse expiredDone =
        callback(expired, token(expired.nonce(), subject, CLIENT_ID, ISSUER, -120, KEY, null));
    Started cancelled = startSignIn();
    MockHttpServletResponse cancelledDone =
        returnFromGoogle(cancelled, "&error=access_denied", cancelled.binding());
    Started unavailable = startSignIn();
    TOKEN_STATUS.set(503);
    MockHttpServletResponse unavailableDone;
    try {
      unavailableDone = callback(unavailable, valid(unavailable, subject));
    } finally {
      TOKEN_STATUS.set(200);
    }

    for (MockHttpServletResponse failed :
        List.of(forgedDone, audienceDone, expiredDone, cancelledDone, unavailableDone)) {
      assertThat(outcome(failed)).isEqualTo("failed");
      assertThat(cookie(failed, "access_token")).isNull();
    }
    assertThat(openSessions(owner.accountId())).isEqualTo(sessionsBefore);
    assertThat(linkOf(owner.accountId())).isEqualTo(linked);
    // BR-AUTH-180: the existing session and password sign-in still work.
    assertThat(
            mvc.perform(get("/api/me").cookie(owner.cookie()))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(200);
    assertThat(signIn.signIn(emailOf(owner.accountId()), TestSessions.PASSWORD)).isNotNull();
  }

  @Test
  @Tag("AC-S2-F12-006-04")
  @Tag("BR-AUTH-56")
  void aLinkedIdentityOfAnAccountWithoutARoleOpensNoSession() throws Exception {
    String email = IdentityFixtures.email("google-no-role");
    UUID account = fixtures.staff(email, TestSessions.PASSWORD, false, RoleCode.FINANCE_STAFF);
    String subject = subject();
    jdbc.update(
        "INSERT INTO google_identity (account_id, issuer, subject, linked_at) VALUES (?, ?, ?, now())",
        account,
        ISSUER,
        subject);
    jdbc.update("DELETE FROM account_role WHERE account_id = ?", account);

    Started started = startSignIn();
    MockHttpServletResponse refused = callback(started, valid(started, subject));

    assertThat(reason(refused)).isEqualTo("NOT_ELIGIBLE");
    assertThat(cookie(refused, "access_token")).isNull();
    assertThat(openSessions(account)).isZero();
  }

  private MockHttpServletResponse adminWrite(
      MockHttpServletRequestBuilder request, Session admin, String body) throws Exception {
    return mvc.perform(
            request
                .with(csrf())
                .cookie(admin.cookie())
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content(body))
        .andReturn()
        .getResponse();
  }

  private String linkOf(UUID account) {
    return jdbc.queryForObject(
        "SELECT issuer || ' ' || subject || ' ' || linked_at::text FROM google_identity"
            + " WHERE account_id = ?",
        String.class,
        account);
  }

  /** One started authorization: the state and nonce sent to Google and the binding cookie. */
  private record Started(String state, String nonce, String binding) {}

  private Started startLink(Session as) throws Exception {
    return started(
        mvc.perform(post("/api/me/google-identity/link-requests").with(csrf()).cookie(as.cookie()))
            .andReturn()
            .getResponse());
  }

  private Started startSignIn() throws Exception {
    String address =
        "10."
            + ThreadLocalRandom.current().nextInt(256)
            + "."
            + ThreadLocalRandom.current().nextInt(256)
            + "."
            + ThreadLocalRandom.current().nextInt(1, 255);
    return started(
        mvc.perform(
                post("/api/auth/google/sign-in-requests")
                    .with(csrf())
                    .with(request -> {
                      request.setRemoteAddr(address);
                      return request;
                    }))
            .andReturn()
            .getResponse());
  }

  private Started started(MockHttpServletResponse response) throws Exception {
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    String url =
        json.readTree(response.getContentAsString()).get("data").get("authorizationUrl").asText();
    Map<String, String> query = new LinkedHashMap<>();
    UriComponentsBuilder.fromUriString(url)
        .build()
        .getQueryParams()
        .forEach((k, v) -> query.put(k, URLDecoder.decode(v.get(0), StandardCharsets.UTF_8)));
    assertThat(query)
        .containsEntry("client_id", CLIENT_ID)
        .containsEntry("scope", "openid")
        .containsEntry("response_type", "code");
    Cookie binding = cookie(response, "google_binding");
    assertThat(binding).isNotNull();
    assertThat(response.getHeaders(HttpHeaders.SET_COOKIE).toString())
        .contains("HttpOnly")
        .contains("SameSite=Lax");
    return new Started(query.get("state"), query.get("nonce"), binding.getValue());
  }

  private MockHttpServletResponse callback(Started started, String idToken) throws Exception {
    NEXT_TOKEN.set(idToken);
    return returnFromGoogle(started, "&code=" + CODE, started.binding());
  }

  private MockHttpServletResponse returnFromGoogle(Started started, String extra, String binding)
      throws Exception {
    MockHttpServletResponse response =
        mvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                        URI.create(
                            "/api/auth/google/callback?state="
                                + java.net.URLEncoder.encode(
                                    started.state(), StandardCharsets.UTF_8)
                                + extra))
                    .cookie(new Cookie("google_binding", binding)))
            .andReturn()
            .getResponse();
    assertThat(response.getStatus()).isEqualTo(302);
    assertThat(response.getHeader(HttpHeaders.LOCATION)).startsWith(FRONTEND + "/google/result?");
    return response;
  }

  private String valid(Started started, String subject) throws Exception {
    return token(started.nonce(), subject, CLIENT_ID, ISSUER, 300, KEY, null);
  }

  private static String token(
      String nonce,
      String subject,
      String audience,
      String issuer,
      long expiresInSeconds,
      RSAKey key,
      String email)
      throws Exception {
    Instant now = Instant.now();
    JWTClaimsSet.Builder claims =
        new JWTClaimsSet.Builder()
            .issuer(issuer)
            .audience(audience)
            .subject(subject)
            .issueTime(Date.from(now.minusSeconds(Math.abs(expiresInSeconds) + 60)))
            .expirationTime(Date.from(now.plusSeconds(expiresInSeconds)))
            .claim("nonce", nonce);
    if (email != null) {
      claims.claim("email", email).claim("email_verified", true);
    }
    SignedJWT jwt =
        new SignedJWT(
            new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(KEY.getKeyID()).build(),
            claims.build());
    jwt.sign(new RSASSASigner(key));
    return jwt.serialize();
  }

  private static String outcome(MockHttpServletResponse response) {
    return query(response).get("outcome");
  }

  private static String reason(MockHttpServletResponse response) {
    return query(response).get("reason");
  }

  private static Map<String, String> query(MockHttpServletResponse response) {
    Map<String, String> query = new LinkedHashMap<>();
    UriComponentsBuilder.fromUriString(response.getHeader(HttpHeaders.LOCATION))
        .build()
        .getQueryParams()
        .forEach((k, v) -> query.put(k, v.get(0)));
    return query;
  }

  private static Cookie cookie(MockHttpServletResponse response, String name) {
    Cookie found = response.getCookie(name);
    return found == null || found.getValue() == null || found.getValue().isEmpty() ? null : found;
  }

  private String emailOf(UUID account) {
    return jdbc.queryForObject(
        "SELECT login_email FROM user_account WHERE id = ?", String.class, account);
  }

  private long openSessions(UUID account) {
    return count(
        "SELECT count(*) FROM dms_session WHERE account_id = '"
            + account
            + "' AND revoked_at IS NULL");
  }

  private long count(String sql) {
    return jdbc.queryForObject(sql, Long.class);
  }

  private static String subject() {
    return "google-sub-" + UUID.randomUUID();
  }

  private static RSAKey key(String id) {
    try {
      return new RSAKeyGenerator(2048).keyID(id).generate();
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  /** A local identity provider: a token endpoint and the JWKS of {@link #KEY}. */
  private static HttpServer identityProvider() {
    try {
      HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
      server.createContext(
          "/certs", exchange -> respond(exchange, 200, new JWKSet(KEY.toPublicJWK()).toString()));
      server.createContext(
          "/token",
          exchange -> {
            String form =
                new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            boolean ok =
                form.contains("code=" + CODE)
                    && form.contains("client_secret=dms-test-secret")
                    && form.contains("grant_type=authorization_code");
            if (TOKEN_STATUS.get() != 200 || !ok || NEXT_TOKEN.get() == null) {
              respond(exchange, 400, "{\"error\":\"invalid_grant\"}");
              return;
            }
            respond(
                exchange,
                200,
                "{\"id_token\":\""
                    + NEXT_TOKEN.get()
                    + "\",\"access_token\":\"unused\",\"token_type\":\"Bearer\"}");
          });
      server.start();
      return server;
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  private static void respond(HttpExchange exchange, int status, String body) throws IOException {
    byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().add("Content-Type", "application/json");
    exchange.sendResponseHeaders(status, bytes.length);
    try (OutputStream out = exchange.getResponseBody()) {
      out.write(bytes);
    }
  }
}
