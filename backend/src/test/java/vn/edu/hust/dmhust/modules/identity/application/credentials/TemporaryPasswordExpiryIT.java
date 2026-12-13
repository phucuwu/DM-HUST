package vn.edu.hust.dmhust.modules.identity.application.credentials;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.application.session.SignedInResult;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** S2-F12 T047: a temporary password works until exactly one hour after issuance (001-04). */
class TemporaryPasswordExpiryIT extends CredentialsIT {

  @Autowired PlatformTransactionManager transactions;

  private static final Instant T = Instant.parse("2026-12-07T02:00:00Z");
  private static final String NEW_PASSWORD = "a brand new passphrase 2026";

  @Test
  @Tag("AC-S2-F12-001-04")
  @Tag("BR-AUTH-193")
  void aTemporaryPasswordSignsInUntilJustBeforeOneHourAndIsRefusedFromThenOn() throws Exception {
    clock.set(T);
    Session admin = sessions.staff("expiry-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    Session target = sessions.student("expiry-target");
    String temporary = reset(admin, target.accountId());
    String email = emailOf(target.accountId());

    clock.set(T.plus(Duration.ofHours(1)).minusMillis(1));
    SignedInResult before = signIn.signIn(email, temporary);
    assertThat(before.accountId()).isEqualTo(target.accountId());

    long sessionsBefore = openSessions(target.accountId());
    clock.set(T.plus(Duration.ofHours(1)));
    DomainException refused =
        catchThrowableOfType(DomainException.class, () -> signIn.signIn(email, temporary));

    assertThat(refused.code()).isEqualTo("AUTH_INVALID_CREDENTIALS");
    assertThat(openSessions(target.accountId())).isEqualTo(sessionsBefore);
    assertThat(
            jdbc.queryForObject(
                "SELECT failed_login_count FROM user_account WHERE id = ?",
                Integer.class,
                target.accountId()))
        .as("a refused expired password counts no failure")
        .isZero();
  }

  @Test
  @Tag("AC-S2-F12-001-04")
  @Tag("BR-AUTH-193")
  void anExpiredTemporaryPasswordIsRefusedAsTheCurrentPassword() throws Exception {
    clock.set(T);
    Session admin = sessions.staff("expiry-change-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    Session target = sessions.student("expiry-change");
    String temporary = reset(admin, target.accountId());
    String hash = hashOf(target.accountId());
    clock.set(T.plus(Duration.ofMinutes(59)));
    SignedInResult session = signIn.signIn(emailOf(target.accountId()), temporary);

    clock.set(T.plus(Duration.ofHours(1)));
    MockHttpServletResponse response = changePassword(session, temporary);

    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(400);
    assertThat(error(response).get("details").toString()).contains("EXPIRED");
    assertThat(hashOf(target.accountId())).isEqualTo(hash);
  }

  @Test
  @Tag("AC-S2-F12-001-04")
  @Tag("BR-AUTH-193")
  void theOwnersChangeBeforeExpiryClearsTheExpiry() throws Exception {
    clock.set(T);
    Session admin = sessions.staff("expiry-clear-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    Session target = sessions.student("expiry-clear");
    String temporary = reset(admin, target.accountId());
    clock.set(T.plus(Duration.ofMinutes(10)));
    SignedInResult session = signIn.signIn(emailOf(target.accountId()), temporary);

    MockHttpServletResponse response = changePassword(session, temporary);

    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(204);
    assertThat(
            jdbc.queryForObject(
                "SELECT temporary_password_expires_at IS NULL AND NOT must_change_password"
                    + " FROM user_account WHERE id = ?",
                Boolean.class,
                target.accountId()))
        .isTrue();
  }

  @Test
  @Tag("AC-S2-F12-001-04")
  @Tag("BR-AUTH-193")
  void aSignInThatWaitsForTheAccountLockPastTheExpiryIsRefused() throws Exception {
    clock.set(T);
    Session admin = sessions.staff("expiry-wait-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    Session target = sessions.student("expiry-wait");
    String temporary = reset(admin, target.accountId());
    String email = emailOf(target.accountId());
    long sessionsBefore = openSessions(target.accountId());
    clock.set(T.plus(Duration.ofHours(1)).minusMillis(1));
    TransactionTemplate tx = new TransactionTemplate(transactions);
    CountDownLatch holding = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      Future<?> holder =
          pool.submit(() ->
              tx.executeWithoutResult(status -> {
                jdbc.queryForList(
                    "SELECT id FROM user_account WHERE id = ? FOR UPDATE", target.accountId());
                holding.countDown();
                await(release);
              }));
      assertThat(holding.await(5, TimeUnit.SECONDS)).isTrue();
      Future<SignedInResult> waiting = pool.submit(() -> signIn.signIn(email, temporary));
      awaitRowLockWaiter();
      clock.set(T.plus(Duration.ofHours(1)));
      release.countDown();
      holder.get(5, TimeUnit.SECONDS);

      ExecutionException refused =
          catchThrowableOfType(ExecutionException.class, () -> waiting.get(5, TimeUnit.SECONDS));
      assertThat(refused.getCause())
          .isInstanceOfSatisfying(
              DomainException.class,
              e -> assertThat(e.code()).isEqualTo("AUTH_INVALID_CREDENTIALS"));
      assertThat(openSessions(target.accountId())).isEqualTo(sessionsBefore);
    } finally {
      release.countDown();
      pool.shutdownNow();
    }
  }

  @Test
  @Tag("AC-S2-F12-001-04")
  @Tag("AC-S2-F12-006-04")
  @Tag("BR-AUTH-193")
  void aGoogleSignInThatWaitsForTheAccountLockPastTheExpiryIsRefused() throws Exception {
    clock.set(T);
    Session admin = sessions.staff("expiry-google-wait-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    Session target = sessions.student("expiry-google-wait");
    String temporary = reset(admin, target.accountId());
    String email = emailOf(target.accountId());
    long sessionsBefore = openSessions(target.accountId());
    clock.set(T.plus(Duration.ofHours(1)).minusMillis(1));
    TransactionTemplate tx = new TransactionTemplate(transactions);
    CountDownLatch holding = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      Future<?> holder =
          pool.submit(() ->
              tx.executeWithoutResult(status -> {
                jdbc.queryForList(
                    "SELECT id FROM user_account WHERE id = ? FOR UPDATE", target.accountId());
                holding.countDown();
                await(release);
              }));
      assertThat(holding.await(5, TimeUnit.SECONDS)).isTrue();
      Future<SignedInResult> waiting = pool.submit(() -> signIn.signInLinked(target.accountId()));
      awaitRowLockWaiter();
      clock.set(T.plus(Duration.ofHours(1)));
      release.countDown();
      holder.get(5, TimeUnit.SECONDS);

      ExecutionException refused =
          catchThrowableOfType(ExecutionException.class, () -> waiting.get(5, TimeUnit.SECONDS));
      assertThat(refused.getCause())
          .isInstanceOfSatisfying(
              DomainException.class,
              e -> assertThat(e.code()).isEqualTo("AUTH_INVALID_CREDENTIALS"));
      assertThat(openSessions(target.accountId())).isEqualTo(sessionsBefore);
    } finally {
      release.countDown();
      pool.shutdownNow();
    }
  }

  /** Waits until another session waits for a row lock, at most five seconds. */
  private void awaitRowLockWaiter() throws InterruptedException {
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
    while (System.nanoTime() < deadline) {
      Long waiters =
          jdbc.queryForObject(
              "SELECT count(*) FROM pg_stat_activity"
                  + " WHERE wait_event_type = 'Lock' AND pid <> pg_backend_pid()",
              Long.class);
      if (waiters != null && waiters > 0) {
        return;
      }
      Thread.sleep(20);
    }
    throw new AssertionError("no session waited for the account row lock");
  }

  private static void await(CountDownLatch latch) {
    try {
      latch.await(5, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  private String reset(Session admin, UUID target) throws Exception {
    MockHttpServletResponse response = action(admin, target, "password-reset", REASON);
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    assertThat(Instant.parse(data(response).get("expiresAt").asText()))
        .isEqualTo(T.plus(Duration.ofHours(1)));
    return data(response).get("temporaryPassword").asText();
  }

  private MockHttpServletResponse changePassword(SignedInResult session, String current)
      throws Exception {
    String body =
        json.writeValueAsString(
            java.util.Map.of("currentPassword", current, "newPassword", NEW_PASSWORD));
    return mvc.perform(
            post("/api/me/password")
                .with(csrf())
                .cookie(
                    new Cookie(
                        "access_token", codec.encode(session.accountId(), session.sessionId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andReturn()
        .getResponse();
  }

  private long openSessions(UUID account) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM dms_session WHERE account_id = ? AND revoked_at IS NULL",
        Long.class,
        account);
  }
}
