package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.identity.application.port.read.AccountReadRepository;
import vn.edu.hust.dmhust.modules.identity.application.port.read.RefreshOwnerRow;
import vn.edu.hust.dmhust.modules.identity.application.port.read.SessionReadRepository;
import vn.edu.hust.dmhust.modules.identity.domain.LockoutPolicy;
import vn.edu.hust.dmhust.modules.identity.domain.SessionAccount;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountWriteRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * The conditional single-statement updates of identity (research B4, SD-03, SD-04, B11), run on
 * PostgreSQL. The lockout statement is compared step by step with the {@link LockoutPolicy} model.
 */
class IdentityRepositoryAdaptersIT extends PostgresIT {

  private static final Instant T = Instant.parse("2026-11-21T08:00:00Z");

  @Autowired AccountReadRepository accountRead;
  @Autowired AccountWriteRepository accountWrite;
  @Autowired SessionWriteRepository sessionWrite;
  @Autowired SessionReadRepository sessionRead;
  @Autowired JdbcTemplate jdbc;

  // Lockout (research B4) -------------------------------------------------------------------------

  @Test
  @Tag("AC-S1-F02-011-04")
  void theFailureStatementBehavesExactlyLikeTheLockoutModel() {
    UUID account = account();
    LockoutPolicy.State model = LockoutPolicy.State.CLEAN;
    // Five failures, attempts while locked, expiry, a new count, a second lock, then a success.
    long[] offsets = {0, 10, 20, 30, 40, 60, 600, 940, 941, 942, 943, 944, 945, 946};
    for (long offset : offsets) {
      Instant now = T.plusSeconds(offset);
      LockoutPolicy policy = new LockoutPolicy(Clock.fixed(now, ZoneOffset.UTC));
      boolean locked = policy.isLocked(model);
      model = policy.afterFailure(model);
      if (!locked) {
        LockoutPolicy.State db = accountWrite.recordFailedSignIn(account, now);
        assertThat(db).as("after a failure at +%ds", offset).isEqualTo(model);
      }
      assertThat(stored(account)).as("stored at +%ds", offset).isEqualTo(model);
    }
    assertThat(stored(account).lockedUntil())
        .as("the account was locked a second time")
        .isNotNull();

    accountWrite.recordSuccessfulSignIn(account);
    assertThat(stored(account)).isEqualTo(LockoutPolicy.State.CLEAN);
  }

  @Test
  @Tag("AC-S1-F02-011-05")
  void parallelFailuresLockOnceAnchoredAtTheFirstCrossing() throws Exception {
    UUID account = account();
    ExecutorService pool = Executors.newFixedThreadPool(10);
    try {
      List<CompletableFuture<LockoutPolicy.State>> attempts = new ArrayList<>();
      for (int i = 0; i < 10; i++) {
        attempts.add(
            CompletableFuture.supplyAsync(() -> accountWrite.recordFailedSignIn(account, T), pool));
      }
      attempts.forEach(CompletableFuture::join);
    } finally {
      pool.shutdown();
    }
    LockoutPolicy.State state = stored(account);
    assertThat(state.lockedUntil()).isEqualTo(T.plus(LockoutPolicy.LOCK_DURATION));
    assertThat(state.failedCount()).isBetween(5, 10);
  }

  // Session revocation (SD-04, B11) ---------------------------------------------------------------

  @Test
  @Tag("AC-S1-F02-003-09")
  @Tag("BR-AUTH-12")
  @Tag("BR-AUTH-14")
  void revokingAnAccountsSessionsRevokesOnlyLiveOnesAndTheirUnrotatedRefreshTokens() {
    UUID account = account();
    UUID other = account();
    UUID live1 = session(account);
    UUID live2 = session(account);
    UUID alreadyRevoked = session(account);
    jdbc.update(
        "UPDATE dms_session SET revoked_at = ?, revocation_reason = 'LOGOUT' WHERE id = ?",
        java.sql.Timestamp.from(T.minusSeconds(60)),
        alreadyRevoked);
    UUID otherAccountsSession = session(other);
    String unrotated = refresh(live1);
    String rotated = refresh(live1);
    jdbc.update("UPDATE refresh_token SET rotated_at = now() WHERE token_hash = ?", rotated);

    int revoked = sessionWrite.revokeSessions(account, "PASSWORD_RESET", T);

    assertThat(revoked).isEqualTo(2);
    assertThat(reason(live1)).isEqualTo("PASSWORD_RESET");
    assertThat(reason(live2)).isEqualTo("PASSWORD_RESET");
    assertThat(reason(alreadyRevoked)).as("an earlier revocation is kept").isEqualTo("LOGOUT");
    assertThat(reason(otherAccountsSession)).isNull();
    assertThat(refreshRevoked(unrotated)).isTrue();
    assertThat(refreshRevoked(rotated)).as("a rotated token is not touched").isFalse();
  }

  @Test
  @Tag("AC-S1-F02-012-01")
  void revokingAllButOneSessionKeepsTheCurrentOne() {
    UUID account = account();
    UUID current = session(account);
    UUID other = session(account);

    int revoked = sessionWrite.revokeSessionsExcept(account, current, "PASSWORD_CHANGED", T);

    assertThat(revoked).isEqualTo(1);
    assertThat(reason(current)).isNull();
    assertThat(reason(other)).isEqualTo("PASSWORD_CHANGED");
  }

  // Refresh rotation (SD-03) ----------------------------------------------------------------------

  @Test
  @Tag("AC-S1-F02-003-05")
  void aRefreshTokenRotatesOnceAndItsReuseIsDetected() {
    UUID account = account();
    UUID session = session(account);
    String first = refresh(session);

    Optional<UUID> rotatedFor = sessionWrite.rotateRefreshToken(first, "b".repeat(64), T);
    assertThat(rotatedFor).contains(session);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM refresh_token WHERE token_hash = ?",
                Integer.class,
                "b".repeat(64)))
        .isEqualTo(1);

    assertThat(sessionWrite.rotateRefreshToken(first, "c".repeat(64), T))
        .as("a second use of the same token")
        .isEmpty();
    assertThat(sessionRead.refreshOwner(first).map(RefreshOwnerRow::sessionId)).contains(session);
  }

  @Test
  @Tag("AC-S1-F02-003-05")
  void aRefreshTokenOfARevokedSessionDoesNotRotate() {
    UUID account = account();
    UUID session = session(account);
    String token = refresh(session);
    sessionWrite.revokeSessions(account, "LOGOUT", T);

    assertThat(sessionWrite.rotateRefreshToken(token, "d".repeat(64), T)).isEmpty();
  }

  // Per-request session check (SD-04) -------------------------------------------------------------

  @Test
  @Tag("AC-S1-F02-003-01")
  @Tag("BR-AUTH-16")
  @Tag("BR-AUTH-18")
  @Tag("BR-AUTH-19")
  @Tag("BR-AUTH-20")
  @Tag("BR-AUTH-75")
  void anOrdinaryRequestTouchesALiveSessionAndReturnsItsAccount() {
    UUID account = account();
    jdbc.update(
        "INSERT INTO account_role (account_id, role_code, classification, assigned_at)"
            + " VALUES (?, 'STUDENT', 'STUDENT', now())",
        account);
    UUID session = session(account);

    Optional<SessionAccount> touched = sessionWrite.touchSession(session, account, T);

    assertThat(touched).isPresent();
    assertThat(touched.get().classification()).isEqualTo("STUDENT");
    assertThat(touched.get().mustChangePassword()).isFalse();
    assertThat(touched.get().roleCodes()).containsExactly("STUDENT");
    assertThat(lastActivity(session)).isEqualTo(T);
    assertThat(accountRead.findSummaryById(account))
        .get()
        .satisfies(s -> {
          assertThat(s.loginEmail()).isEqualTo(account + "@example.test");
          assertThat(s.roleCodes()).containsExactly("STUDENT");
        });
    assertThat(accountRead.findContactById(account))
        .get()
        .satisfies(c -> assertThat(c.loginEmail()).isEqualTo(account + "@example.test"));
    assertThat(accountRead.findPasswordHashById(account)).contains("{argon2}x");
  }

  @Test
  @Tag("AC-S1-F02-003-01")
  @Tag("BR-AUTH-16")
  @Tag("BR-AUTH-18")
  @Tag("BR-AUTH-19")
  @Tag("BR-AUTH-20")
  @Tag("BR-AUTH-75")
  void aSessionIdleForThirtyMinutesIsExpiredToTheSecond() {
    UUID account = account();
    UUID almost = session(account);
    UUID exactly = session(account);
    Instant lastActivity = T.minus(Duration.ofMinutes(1));

    assertThat(
            sessionWrite.touchSession(
                almost, account, lastActivity.plus(Duration.ofMinutes(30)).minusSeconds(1)))
        .as("29:59 after the last activity")
        .isPresent();
    assertThat(
            sessionWrite.touchSession(exactly, account, lastActivity.plus(Duration.ofMinutes(30))))
        .as("30:00 after the last activity")
        .isEmpty();
    assertThat(lastActivity(exactly))
        .as("an expired session is not revived")
        .isEqualTo(lastActivity);
  }

  @Test
  @Tag("AC-S1-F02-003-02")
  @Tag("BR-AUTH-17")
  void aBackgroundRequestChecksWithoutExtendingTheSession() {
    UUID account = account();
    UUID session = session(account);
    Instant before = lastActivity(session);

    assertThat(sessionRead.peekSession(session, account, T)).isPresent();
    assertThat(lastActivity(session)).isEqualTo(before);
  }

  @Test
  @Tag("AC-S1-F02-003-09")
  @Tag("BR-AUTH-12")
  @Tag("BR-AUTH-14")
  void aRevokedSessionAnInactiveAccountOrAnotherAccountsTokenIsRefused() {
    UUID account = account();
    UUID revoked = session(account);
    sessionWrite.revokeSessions(account, "LOGOUT", T.minusSeconds(1));
    assertThat(sessionWrite.touchSession(revoked, account, T)).isEmpty();
    assertThat(sessionRead.peekSession(revoked, account, T)).isEmpty();

    UUID inactive = account();
    UUID inactiveSession = session(inactive);
    jdbc.update(
        "UPDATE user_account SET is_active = false, deactivated_at = now() WHERE id = ?", inactive);
    assertThat(sessionWrite.touchSession(inactiveSession, inactive, T)).isEmpty();

    UUID owner = account();
    UUID ownersSession = session(owner);
    assertThat(sessionWrite.touchSession(ownersSession, account(), T))
        .as("the token's subject must own the session")
        .isEmpty();
  }

  // helpers ---------------------------------------------------------------------------------------

  private Instant lastActivity(UUID session) {
    return jdbc.queryForObject(
            "SELECT last_activity_at FROM dms_session WHERE id = ?",
            java.sql.Timestamp.class,
            session)
        .toInstant();
  }

  private UUID account() {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account (id, login_email, classification, password_hash, created_at,"
            + " updated_at, version) VALUES (?, ?, 'STUDENT', '{argon2}x', now(), now(), 0)",
        id,
        id + "@example.test");
    return id;
  }

  private UUID session(UUID account) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO dms_session (id, account_id, created_at, last_activity_at) VALUES (?, ?, ?, ?)",
        id,
        account,
        java.sql.Timestamp.from(T.minus(Duration.ofMinutes(5))),
        java.sql.Timestamp.from(T.minus(Duration.ofMinutes(1))));
    return id;
  }

  private String refresh(UUID session) {
    String hash =
        UUID.randomUUID().toString().replace("-", "")
            + UUID.randomUUID().toString().replace("-", "");
    jdbc.update(
        "INSERT INTO refresh_token (id, session_id, token_hash, issued_at) VALUES (?, ?, ?, now())",
        UUID.randomUUID(),
        session,
        hash);
    return hash;
  }

  private LockoutPolicy.State stored(UUID account) {
    Map<String, Object> row =
        jdbc.queryForMap(
            "SELECT failed_login_count, locked_until FROM user_account WHERE id = ?", account);
    java.sql.Timestamp locked = (java.sql.Timestamp) row.get("locked_until");
    return new LockoutPolicy.State(
        ((Number) row.get("failed_login_count")).intValue(),
        locked == null ? null : locked.toInstant());
  }

  private String reason(UUID session) {
    return jdbc.queryForObject(
        "SELECT revocation_reason FROM dms_session WHERE id = ?", String.class, session);
  }

  private boolean refreshRevoked(String hash) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT revoked_at IS NOT NULL FROM refresh_token WHERE token_hash = ?",
            Boolean.class,
            hash));
  }
}
