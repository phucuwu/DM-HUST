package vn.edu.hust.dmhust.modules.identity.application.credentials;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import vn.edu.hust.dmhust.support.Race;

/** S2-F12 T053: recovery steps that race each other or a deactivation, on real PostgreSQL. */
class RecoveryRaceIT extends RecoveryIT {

  private static final int RUNS = 10;

  @Test
  @Tag("AC-S2-F12-004-02")
  void twoSimultaneousConfirmationsOfOneLinkIssueOnePassword() throws Exception {
    UUID owner = sessions.student("race-confirm").accountId();
    withTemporaryPassword(owner);
    at(Duration.ofSeconds(30));
    requestReplacement(emailOf(owner));
    String token = mail.lastToken("CONFIRM", emailOf(owner));
    AtomicReference<MockHttpServletResponse> a = new AtomicReference<>();
    AtomicReference<MockHttpServletResponse> b = new AtomicReference<>();

    Race.run(() -> a.set(call(() -> confirm(token))), () -> b.set(call(() -> confirm(token))));

    assertThat(List.of(a.get().getStatus(), b.get().getStatus()))
        .containsExactlyInAnyOrder(202, 409);
    assertThat(mail.sent()).as("the reset email and one replacement").hasSize(2);
  }

  @Test
  @Tag("AC-S2-F12-005-03")
  void twoSimultaneousCompletionsOfOneLinkChangeThePasswordOnce() throws Exception {
    UUID owner = sessions.student("race-complete").accountId();
    requestReset(emailOf(owner));
    String token = mail.lastToken("RESET", emailOf(owner));
    AtomicReference<MockHttpServletResponse> a = new AtomicReference<>();
    AtomicReference<MockHttpServletResponse> b = new AtomicReference<>();

    Race.run(
        () -> a.set(call(() -> completeReset(token, NEW_PASSWORD))),
        () -> b.set(call(() -> completeReset(token, "a different passphrase 2026"))));

    assertThat(List.of(a.get().getStatus(), b.get().getStatus()))
        .containsExactlyInAnyOrder(204, 409);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_event WHERE event_type = 'PASSWORD_RESET_COMPLETED'"
                    + " AND target_id = ?",
                Long.class,
                owner.toString()))
        .isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F12-004-03")
  void twoSimultaneousReplacementRequestsAcceptAtMostOne() throws Exception {
    UUID owner = sessions.student("race-request").accountId();
    withTemporaryPassword(owner);
    at(Duration.ofSeconds(30));

    Race.run(
        () -> call(() -> requestReplacement(emailOf(owner))),
        () -> call(() -> requestReplacement(emailOf(owner))));

    assertThat(links(owner, "REPLACEMENT_CONFIRMATION")).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F12-003-04")
  @Tag("BR-AUTH-27")
  void aCompletionRacingADeactivationNeverCompletesOnAnInactiveAccount() throws Exception {
    for (int run = 0; run < RUNS; run++) {
      UUID owner = sessions.student("race-deactivate").accountId();
      requestReset(emailOf(owner));
      String token = mail.lastToken("RESET", emailOf(owner));
      String hash = hashOf(owner);
      AtomicReference<MockHttpServletResponse> completion = new AtomicReference<>();
      AtomicReference<MockHttpServletResponse> deactivation = new AtomicReference<>();

      Race.run(
          () -> completion.set(call(() -> completeReset(token, NEW_PASSWORD))),
          () -> deactivation.set(call(() -> action(admin, owner, "deactivate", REASON))));

      assertThat(deactivation.get().getStatus()).as("run %d", run).isEqualTo(200);
      if (completion.get().getStatus() == 204) {
        // The completion committed first; the deactivation then ended sessions and links.
        assertThat(openSessions(owner)).isZero();
      } else {
        assertThat(completion.get().getStatus()).as("run %d", run).isEqualTo(409);
        assertThat(hashOf(owner)).as("run %d", run).isEqualTo(hash);
      }
      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM account_action_link WHERE account_id = ?"
                      + " AND consumed_at IS NULL AND invalidated_at IS NULL",
                  Long.class,
                  owner))
          .isZero();
    }
  }

  private static <T> T call(java.util.concurrent.Callable<T> request) {
    try {
      return request.call();
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }
}
