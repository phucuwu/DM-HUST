package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import jakarta.servlet.http.Cookie;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.dmhust.support.TestKeys;
import vn.edu.hust.probe.WhoAmIProbeController;

/**
 * The per-request session check through the real security chain (research SD-03, SD-04; T027 to
 * T030): only a DMS access token whose session is live, recent and of an Active account
 * authenticates; roles come from {@code account_role}; a background request does not extend the
 * session; an unapproved Student is held to the pre-approval allowlist.
 */
@AutoConfigureMockMvc
@Import(WhoAmIProbeController.class)
class SessionAuthenticationIT extends PostgresIT {

  private static final String WHOAMI = "/api/probe/whoami";

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired DmsJwtCodec codec;

  @Test
  @Tag("AC-S1-F02-003-09")
  @Tag("BR-AUTH-12")
  @Tag("BR-AUTH-14")
  void withoutAnAccessTokenTheRequestIsAuthRequired() throws Exception {
    MockHttpServletResponse response = mvc.perform(get(WHOAMI)).andReturn().getResponse();
    assertThat(response.getStatus()).isEqualTo(401);
    assertThat(response.getContentAsString()).contains("\"code\":\"AUTH_REQUIRED\"");
  }

  @Test
  @Tag("AC-S1-F02-005-01")
  @Tag("BR-AUTH-04")
  void aLiveSessionAuthenticatesWithItsRolesFromTheDatabase() throws Exception {
    UUID account = staff(RoleCode.HOUSING_MANAGER, RoleCode.FINANCE_STAFF);
    UUID session = session(account, Duration.ofMinutes(1));

    MvcResult result =
        mvc.perform(withToken(get(WHOAMI), codec.encode(account, session))).andReturn();
    MockHttpServletResponse response = result.getResponse();

    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(response.getContentAsString())
        .contains(account.toString())
        .contains(session.toString())
        .contains("\"classification\":\"STAFF\"")
        .contains("\"roles\":[\"FINANCE_STAFF\",\"HOUSING_MANAGER\"]");
    assertThat(result.getRequest().getSession(false)).as("no HTTP session").isNull();
  }

  @Test
  @Tag("AC-S1-F02-005-01")
  @Tag("BR-AUTH-04")
  void aRoleRemovedInTheDatabaseIsGoneOnTheNextRequest() throws Exception {
    UUID account = staff(RoleCode.HOUSING_MANAGER, RoleCode.FINANCE_STAFF);
    String token = codec.encode(account, session(account, Duration.ofMinutes(1)));
    jdbc.update(
        "DELETE FROM account_role WHERE account_id = ? AND role_code = 'HOUSING_MANAGER'", account);

    String body =
        mvc.perform(withToken(get(WHOAMI), token)).andReturn().getResponse().getContentAsString();
    assertThat(body).contains("\"roles\":[\"FINANCE_STAFF\"]");
  }

  @Test
  @Tag("AC-S1-F02-003-01")
  @Tag("BR-AUTH-16")
  @Tag("BR-AUTH-18")
  @Tag("BR-AUTH-19")
  @Tag("BR-AUTH-20")
  @Tag("BR-AUTH-75")
  void anOrdinaryRequestRecordsActivityAndABackgroundRequestDoesNot() throws Exception {
    UUID account = staff(RoleCode.HOUSING_MANAGER);
    UUID session = session(account, Duration.ofMinutes(20));
    String token = codec.encode(account, session);
    Instant before = lastActivity(session);

    MockHttpServletResponse background =
        mvc.perform(withToken(get(WHOAMI), token).header("X-Background-Request", "true"))
            .andReturn()
            .getResponse();
    assertThat(background.getStatus()).isEqualTo(200);
    assertThat(lastActivity(session)).as("background: not extended").isEqualTo(before);

    Instant start = Instant.now();
    assertThat(mvc.perform(withToken(get(WHOAMI), token)).andReturn().getResponse().getStatus())
        .isEqualTo(200);
    assertThat(lastActivity(session))
        .as("ordinary: recorded")
        .isAfterOrEqualTo(start.minusMillis(5));
  }

  @Test
  @Tag("AC-S1-F02-003-01")
  @Tag("AC-S1-F02-003-02")
  @Tag("BR-AUTH-16")
  @Tag("BR-AUTH-17")
  @Tag("BR-AUTH-18")
  @Tag("BR-AUTH-19")
  @Tag("BR-AUTH-20")
  @Tag("BR-AUTH-75")
  void anIdleSessionIsRejectedEvenForABackgroundRequest() throws Exception {
    UUID account = staff(RoleCode.HOUSING_MANAGER);
    UUID session = session(account, Duration.ofMinutes(31));
    String token = codec.encode(account, session);

    assertThat(status(withToken(get(WHOAMI), token).header("X-Background-Request", "true")))
        .isEqualTo(401);
    assertThat(status(withToken(get(WHOAMI), token))).isEqualTo(401);
    assertThat(lastActivity(session))
        .as("an idle session is never revived")
        .isBefore(Instant.now().minus(Duration.ofMinutes(30)));
  }

  @Test
  @Tag("AC-S1-F02-003-09")
  @Tag("AC-S1-F02-003-11")
  @Tag("BR-AUTH-12")
  @Tag("BR-AUTH-14")
  @Tag("BR-AUTH-19")
  void aRevokedSessionIsRejectedOnTheNextRequestThoughItsTokenIsUnexpired() throws Exception {
    UUID account = staff(RoleCode.HOUSING_MANAGER);
    UUID session = session(account, Duration.ofMinutes(1));
    String token = codec.encode(account, session);
    assertThat(status(withToken(get(WHOAMI), token))).isEqualTo(200);

    jdbc.update(
        "UPDATE dms_session SET revoked_at = now(), revocation_reason = 'LOGOUT' WHERE id = ?",
        session);

    assertThat(status(withToken(get(WHOAMI), token))).isEqualTo(401);
  }

  @Test
  @Tag("AC-S1-F02-003-09")
  @Tag("BR-AUTH-12")
  @Tag("BR-AUTH-14")
  void anInactiveAccountIsRejected() throws Exception {
    UUID account = staff(RoleCode.HOUSING_MANAGER);
    String token = codec.encode(account, session(account, Duration.ofMinutes(1)));
    jdbc.update(
        "UPDATE user_account SET is_active = false, deactivated_at = now() WHERE id = ?", account);

    assertThat(status(withToken(get(WHOAMI), token))).isEqualTo(401);
  }

  @Test
  @Tag("AC-S1-F02-002-18")
  void onlyAValidDmsTokenForThatSessionAuthenticates() throws Exception {
    UUID account = staff(RoleCode.HOUSING_MANAGER);
    UUID session = session(account, Duration.ofMinutes(1));
    UUID other = staff(RoleCode.HOUSING_MANAGER);

    DmsJwtCodec foreignKey = new DmsJwtCodec(TestKeys.randomJwtKey(), null, Clock.systemUTC());
    DmsJwtCodec elevenMinutesAgo =
        new DmsJwtCodec(
            TestKeys.JWT_SIGNING_KEY,
            null,
            Clock.fixed(Instant.now().minus(Duration.ofMinutes(11)), ZoneOffset.UTC));

    assertThat(status(withToken(get(WHOAMI), foreignKey.encode(account, session))))
        .as("signed with another key")
        .isEqualTo(401);
    assertThat(status(withToken(get(WHOAMI), elevenMinutesAgo.encode(account, session))))
        .as("expired")
        .isEqualTo(401);
    assertThat(status(withToken(get(WHOAMI), codec.encode(other, session))))
        .as("the session belongs to another account")
        .isEqualTo(401);
    assertThat(status(withToken(get(WHOAMI), codec.encode(account, UUID.randomUUID()))))
        .as("unknown session")
        .isEqualTo(401);
    assertThat(status(withToken(get(WHOAMI), "not-a-token"))).as("garbage").isEqualTo(401);
  }

  @Test
  @Tag("AC-S1-F02-013-01")
  void aSignedInStudentWithoutAnApprovedProfileIsHeldToTheAllowlist() throws Exception {
    UUID account = student();
    String token = codec.encode(account, session(account, Duration.ofMinutes(1)));

    MockHttpServletResponse response =
        mvc.perform(withToken(get(WHOAMI), token)).andReturn().getResponse();
    assertThat(response.getStatus()).as("authenticated, so not 401").isEqualTo(403);
    assertThat(response.getContentAsString()).contains("\"code\":\"PROFILE_NOT_APPROVED\"");
  }

  // helpers ---------------------------------------------------------------------------------------

  private static MockHttpServletRequestBuilder withToken(
      MockHttpServletRequestBuilder request, String token) {
    return request.cookie(new Cookie(AuthCookies.ACCESS, token));
  }

  private int status(MockHttpServletRequestBuilder request) throws Exception {
    return mvc.perform(request).andReturn().getResponse().getStatus();
  }

  private UUID staff(RoleCode... roles) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account (id, login_email, classification, full_name, password_hash,"
            + " created_at, updated_at, version)"
            + " VALUES (?, ?, 'STAFF', 'Session Probe', '{argon2}x', now(), now(), 0)",
        id,
        id + "@example.test");
    for (RoleCode role : roles) {
      jdbc.update(
          "INSERT INTO account_role (account_id, role_code, classification, assigned_at)"
              + " VALUES (?, ?, ?, now())",
          id,
          role.name(),
          role.classification().name());
    }
    return id;
  }

  private UUID student() {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account (id, login_email, classification, password_hash, created_at,"
            + " updated_at, version) VALUES (?, ?, 'STUDENT', '{argon2}x', now(), now(), 0)",
        id,
        id + "@example.test");
    jdbc.update(
        "INSERT INTO account_role (account_id, role_code, classification, assigned_at)"
            + " VALUES (?, 'STUDENT', 'STUDENT', now())",
        id);
    return id;
  }

  private UUID session(UUID account, Duration idleFor) {
    UUID id = UUID.randomUUID();
    Instant last = Instant.now().minus(idleFor);
    jdbc.update(
        "INSERT INTO dms_session (id, account_id, created_at, last_activity_at) VALUES (?, ?, ?, ?)",
        id,
        account,
        Timestamp.from(last.minus(Duration.ofMinutes(1))),
        Timestamp.from(last));
    return id;
  }

  private Instant lastActivity(UUID session) {
    return jdbc.queryForObject(
            "SELECT last_activity_at FROM dms_session WHERE id = ?", Timestamp.class, session)
        .toInstant();
  }
}
