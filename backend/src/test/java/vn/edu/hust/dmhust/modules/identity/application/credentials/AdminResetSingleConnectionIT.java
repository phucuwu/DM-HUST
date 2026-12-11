package vn.edu.hust.dmhust.modules.identity.application.credentials;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * With a pool of one connection, a failed delivery is still audited and the reset still answers
 * 200: delivery and its failure audit run after the issuing transaction released its connection.
 */
@TestPropertySource(properties = {"DMS_DB_POOL_MAX_SIZE=1", "DMS_DB_CONNECTION_TIMEOUT_MS=2000"})
class AdminResetSingleConnectionIT extends CredentialsIT {

  @Test
  @Tag("AC-S2-F12-003-02")
  @Tag("BR-AUTH-192")
  void aFailedDeliveryIsAuditedWithASingleConnectionPool() throws Exception {
    clock.set(Instant.now());
    Session admin = sessions.staff("one-conn-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    UUID target = sessions.student("one-conn-target").accountId();
    mail.reset(target);
    mail.failNext();

    MockHttpServletResponse response = action(admin, target, "password-reset", REASON);

    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    assertThat(data(response).get("temporaryPassword").asText()).isNotBlank();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_event"
                    + " WHERE event_type = 'CREDENTIAL_MAIL_FAILED' AND target_id = ?",
                Long.class,
                target.toString()))
        .isEqualTo(1L);
  }
}
