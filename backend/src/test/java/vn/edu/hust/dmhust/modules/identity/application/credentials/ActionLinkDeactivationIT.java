package vn.edu.hust.dmhust.modules.identity.application.credentials;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** S2-F12 T053: deactivation ends every outstanding link for good (003-03). */
class ActionLinkDeactivationIT extends RecoveryIT {

  @Test
  @Tag("AC-S2-F12-003-03")
  @Tag("BR-AUTH-26")
  void deactivationEndsEveryOpenLinkKeepsItsRecordAndReactivationRevivesNone() throws Exception {
    UUID owner = sessions.student("links-deactivated").accountId();
    withTemporaryPassword(owner);
    at(Duration.ofSeconds(30));
    requestReplacement(emailOf(owner));
    requestReset(emailOf(owner));
    String confirmation = mail.lastToken("CONFIRM", emailOf(owner));
    String reset = mail.lastToken("RESET", emailOf(owner));

    assertThat(action(admin, owner, "deactivate", REASON).getStatus()).isEqualTo(200);

    assertThat(
            jdbc.queryForList(
                "SELECT invalidation_reason FROM account_action_link WHERE account_id = ?",
                String.class,
                owner))
        .containsExactlyInAnyOrder("DEACTIVATED", "DEACTIVATED");
    assertThat(action(admin, owner, "reactivate", REASON).getStatus()).isEqualTo(200);
    assertThat(confirm(confirmation).getStatus()).isEqualTo(409);
    assertThat(completeReset(reset, NEW_PASSWORD).getStatus()).isEqualTo(409);
  }
}
