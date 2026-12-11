package vn.edu.hust.dmhust.modules.identity.application.credentials;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.support.TestSessions;

/** S2-F12 T053: Forgot password by an emailed single-use link (005-01 to 005-05). */
class PasswordResetFlowIT extends RecoveryIT {

  @Autowired PlatformTransactionManager transactions;

  @Test
  @Tag("AC-S2-F12-005-01")
  void everyRequestGetsTheSameAnswerAndANewLinkEndsTheOlderOne() throws Exception {
    UUID active = sessions.student("reset-active").accountId();
    UUID inactive = sessions.student("reset-inactive").accountId();
    assertThat(action(admin, inactive, "deactivate", REASON).getStatus()).isEqualTo(200);

    List<MockHttpServletResponse> answers =
        List.of(
            requestReset(emailOf(active)),
            requestReset("nobody-" + UUID.randomUUID() + "@example.test"),
            requestReset(emailOf(inactive)));

    for (MockHttpServletResponse answer : answers) {
      assertThat(answer.getStatus()).isEqualTo(202);
      assertThat(answer.getContentAsString()).isEqualTo(answers.get(0).getContentAsString());
    }
    assertThat(mail.links()).hasSize(1);
    assertThat(mail.links().get(0).expiresAt()).isEqualTo(t0.plus(Duration.ofHours(1)));
    String first = mail.lastToken("RESET", emailOf(active));

    at(Duration.ofSeconds(31));
    requestReset(emailOf(active));
    String second = mail.lastToken("RESET", emailOf(active));

    assertThat(completeReset(first, NEW_PASSWORD).getStatus()).as("superseded").isEqualTo(409);
    assertThat(completeReset(second, NEW_PASSWORD).getStatus()).isEqualTo(204);
  }

  @Test
  @Tag("AC-S2-F12-005-02")
  void theResetLimitsAreSeparateFromTheReplacementLimits() throws Exception {
    UUID owner = sessions.student("reset-limits").accountId();
    withTemporaryPassword(owner);
    for (int i = 1; i <= 5; i++) {
      at(Duration.ofSeconds(30L * i));
      requestReset(emailOf(owner));
    }
    at(Duration.ofSeconds(30L * 5 + 10));
    requestReset(emailOf(owner));
    assertThat(mail.links())
        .as("the sixth reset is denied, inside the cooldown or over the cap")
        .hasSize(5);
    String stillValid = mail.lastToken("RESET", emailOf(owner));

    at(Duration.ofMinutes(10));
    requestReset(emailOf(owner));
    requestReplacement(emailOf(owner));

    assertThat(mail.links().stream().filter(link -> link.kind().equals("RESET"))).hasSize(5);
    assertThat(mail.links().stream().filter(link -> link.kind().equals("CONFIRM"))).hasSize(1);
    assertThat(completeReset(stillValid, NEW_PASSWORD).getStatus())
        .as("a denied request leaves the existing link valid")
        .isEqualTo(204);
  }

  @Test
  @Tag("AC-S2-F12-005-03")
  void aCompletedResetChangesThePasswordConsumesTheLinkAndEndsEverySession() throws Exception {
    UUID owner = sessions.student("reset-complete").accountId();
    signIn.signIn(emailOf(owner), TestSessions.PASSWORD);
    signIn.signIn(emailOf(owner), TestSessions.PASSWORD);
    requestReset(emailOf(owner));
    String token = mail.lastToken("RESET", emailOf(owner));

    MockHttpServletResponse completed = completeReset(token, NEW_PASSWORD);

    assertThat(completed.getStatus()).isEqualTo(204);
    assertThat(completed.getCookies()).as("not signed in").isEmpty();
    assertThat(openSessions(owner)).isZero();
    assertThat(signsIn(owner, NEW_PASSWORD)).isTrue();
    assertThat(signsIn(owner, TestSessions.PASSWORD)).isFalse();
    assertThat(completeReset(token, "another passphrase 2026").getStatus()).isEqualTo(409);
  }

  @Test
  @Tag("AC-S2-F12-005-04")
  @Tag("AC-S2-F12-005-03")
  @Tag("BR-AUTH-187")
  void anUnusableLinkOrAWeakPasswordChangesNothing() throws Exception {
    UUID owner = sessions.student("reset-refused").accountId();
    requestReset(emailOf(owner));
    String token = mail.lastToken("RESET", emailOf(owner));
    String hash = hashOf(owner);
    long sessionsBefore = openSessions(owner);

    assertThat(completeReset("unknown-token", NEW_PASSWORD).getStatus()).isEqualTo(409);
    assertThat(completeReset(token, "short").getStatus()).isEqualTo(400);
    at(Duration.ofHours(1));
    assertThat(completeReset(token, NEW_PASSWORD).getStatus()).as("expired").isEqualTo(409);

    assertThat(hashOf(owner)).isEqualTo(hash);
    assertThat(openSessions(owner)).isEqualTo(sessionsBefore);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM account_action_link WHERE account_id = ? AND consumed_at IS NOT NULL",
                Long.class,
                owner))
        .isZero();
  }

  @Test
  @Tag("AC-S2-F12-005-04")
  void aCompletionThatWaitsForTheAccountLockPastTheLinkExpiryChangesNothing() throws Exception {
    UUID owner = sessions.student("reset-lock-wait").accountId();
    requestReset(emailOf(owner));
    String token = mail.lastToken("RESET", emailOf(owner));
    String hash = hashOf(owner);
    at(Duration.ofHours(1).minusMillis(1));
    TransactionTemplate tx = new TransactionTemplate(transactions);
    CountDownLatch holding = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      Future<?> holder =
          pool.submit(() ->
              tx.executeWithoutResult(status -> {
                jdbc.queryForList("SELECT id FROM user_account WHERE id = ? FOR UPDATE", owner);
                holding.countDown();
                awaitQuietly(release);
              }));
      assertThat(holding.await(5, TimeUnit.SECONDS)).isTrue();
      Future<MockHttpServletResponse> waiting =
          pool.submit(() -> completeReset(token, NEW_PASSWORD));
      awaitRowLockWaiter();
      at(Duration.ofHours(1));
      release.countDown();
      holder.get(5, TimeUnit.SECONDS);

      assertThat(waiting.get(5, TimeUnit.SECONDS).getStatus()).as("expired").isEqualTo(409);
      assertThat(hashOf(owner)).isEqualTo(hash);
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

  private static void awaitQuietly(CountDownLatch latch) {
    try {
      latch.await(5, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  @Test
  @Tag("AC-S2-F12-005-05")
  void aResetThatSupersededATemporaryPasswordLeavesNoForcedChange() throws Exception {
    UUID owner = sessions.student("reset-supersedes").accountId();
    String temporary = withTemporaryPassword(owner);
    requestReset(emailOf(owner));

    assertThat(completeReset(mail.lastToken("RESET", emailOf(owner)), NEW_PASSWORD).getStatus())
        .isEqualTo(204);

    assertThat(signsIn(owner, temporary)).isFalse();
    assertThat(signsIn(owner, NEW_PASSWORD)).isTrue();
    assertThat(
            jdbc.queryForObject(
                "SELECT must_change_password OR temporary_password_expires_at IS NOT NULL"
                    + " FROM user_account WHERE id = ?",
                Boolean.class,
                owner))
        .isFalse();
  }
}
