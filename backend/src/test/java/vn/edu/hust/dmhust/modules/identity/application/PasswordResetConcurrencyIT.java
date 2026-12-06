package vn.edu.hust.dmhust.modules.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.application.session.SignedInResult;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.dmhust.support.TestSessions;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * AC-S1-F02-012-04: an administrator reset racing a sign-in with the old password and a touch of an
 * existing session leaves no live target session, a dead old password and a forced change.
 */
@AutoConfigureMockMvc
class PasswordResetConcurrencyIT extends PostgresIT {

  private static final int RUNS = 50;

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;
  @Autowired SessionWriteRepository statements;

  @Test
  @Tag("AC-S1-F02-012-04")
  void aResetRacingASignInAndATouchLeavesNothingAlive() throws Exception {
    TestSessions sessions = new TestSessions(jdbc, signIn, codec);
    Session admin = sessions.staff("reset-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      for (int run = 0; run < RUNS; run++) {
        String email = IdentityFixtures.email("reset-race");
        UUID target = new IdentityFixtures(jdbc).student(email, TestSessions.PASSWORD);
        SignedInResult existing = signIn.signIn(email, TestSessions.PASSWORD);

        Object[] signInRace =
            ChangePasswordConcurrencyIT.together(
                pool,
                () -> reset(admin, target),
                () -> {
                  try {
                    return signIn.signIn(email, TestSessions.PASSWORD);
                  } catch (DomainException e) {
                    return IdentityErrorCode.valueOf(e.code());
                  }
                });
        assertThat(signInRace[0]).as("run %d", run).isEqualTo(200);

        SignedInResult another = openSessionDirectly(target);
        ChangePasswordConcurrencyIT.together(
            pool,
            () -> reset(admin, target),
            () -> statements.touchSession(another.sessionId(), target, Instant.now()));

        assertThat(
                jdbc.queryForObject(
                    "SELECT count(*) FROM dms_session WHERE account_id = ? AND revoked_at IS NULL",
                    Long.class,
                    target))
            .as("run %d: no live target session", run)
            .isZero();
        assertThat(
                jdbc.queryForObject(
                    "SELECT must_change_password FROM user_account WHERE id = ?",
                    Boolean.class,
                    target))
            .isTrue();
        DomainException old =
            catchThrowableOfType(
                DomainException.class, () -> signIn.signIn(email, TestSessions.PASSWORD));
        assertThat(old.code()).isEqualTo(IdentityErrorCode.AUTH_INVALID_CREDENTIALS.name());
        assertThat(existing).isNotNull();
      }
    } finally {
      pool.shutdownNow();
    }
  }

  /** A live session of {@code account} opened before the next reset (its password is unknown). */
  private SignedInResult openSessionDirectly(UUID account) {
    UUID session = UUID.randomUUID();
    statements.openSession(session, account, UUID.randomUUID().toString(), Instant.now());
    return new SignedInResult(account, session, null);
  }

  private int reset(Session admin, UUID target) throws Exception {
    return mvc.perform(
            post("/api/accounts/" + target + "/password-reset")
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"Synthetic test reason\"}")
                .with(csrf())
                .cookie(admin.cookie()))
        .andReturn()
        .getResponse()
        .getStatus();
  }
}
