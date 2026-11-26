package vn.edu.hust.dmhust.modules.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import jakarta.servlet.http.Cookie;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.application.session.SignedInResult;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.AuthCookies;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * AC-S1-F02-011-09 (FND-37; BR-AUTH-26, 27): a sign-in that read the account as Active, overtaken
 * by a deactivation that commits first, yields no usable session.
 */
@AutoConfigureMockMvc
@Import(SignInDeactivationRaceIT.PauseAfterAccountRead.class)
class SignInDeactivationRaceIT extends PostgresIT {

  private static final String PASSWORD = "a long passphrase";

  /** Pauses a sign-in after its account read, only while the test has armed it. */
  @TestConfiguration(proxyBeanMethods = false)
  static class PauseAfterAccountRead {
    static final AtomicReference<CountDownLatch> READ = new AtomicReference<>();
    static final AtomicReference<CountDownLatch> RESUME = new AtomicReference<>();

    @Bean
    ManageSessionHandler.AfterAccountRead pauseAfterAccountRead() {
      return accountId -> {
        CountDownLatch read = READ.get();
        CountDownLatch resume = RESUME.get();
        if (read == null || resume == null) {
          return;
        }
        read.countDown();
        try {
          resume.await(30, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
        }
      };
    }
  }

  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;
  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;

  @AfterEach
  void disarm() {
    PauseAfterAccountRead.READ.set(null);
    PauseAfterAccountRead.RESUME.set(null);
  }

  @Test
  @Tag("AC-S1-F02-011-09")
  @Tag("BR-AUTH-26")
  @Tag("BR-AUTH-27")
  void aDeactivationCommittedDuringSignInLeavesNoUsableSession() throws Exception {
    String email = IdentityFixtures.email("race");
    IdentityFixtures fixtures = new IdentityFixtures(jdbc);
    UUID account = fixtures.student(email, PASSWORD);

    CountDownLatch read = new CountDownLatch(1);
    CountDownLatch resume = new CountDownLatch(1);
    PauseAfterAccountRead.READ.set(read);
    PauseAfterAccountRead.RESUME.set(resume);

    CompletableFuture<Object> attempt =
        CompletableFuture.supplyAsync(() -> {
          try {
            return signIn.signIn(email, PASSWORD);
          } catch (DomainException e) {
            return IdentityErrorCode.valueOf(e.code());
          }
        });
    assertThat(read.await(30, TimeUnit.SECONDS)).as("sign-in read the account").isTrue();

    fixtures.deactivate(account); // autocommit: committed before the sign-in resumes
    resume.countDown();
    Object outcome = attempt.get(60, TimeUnit.SECONDS);

    if (outcome instanceof SignedInResult signedIn) {
      // Whatever was issued must not work.
      String token = codec.encode(signedIn.accountId(), signedIn.sessionId());
      assertThat(
              mvc.perform(get("/api/me").cookie(new Cookie(AuthCookies.ACCESS, token)))
                  .andReturn()
                  .getResponse()
                  .getStatus())
          .isEqualTo(401);
    } else {
      assertThat(outcome).isEqualTo(IdentityErrorCode.ACCOUNT_NOT_ELIGIBLE);
    }
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM dms_session WHERE account_id = ? AND revoked_at IS NULL",
                Long.class,
                account))
        .as("no live session")
        .isZero();
  }

  @Test
  @Tag("AC-S1-F02-011-09")
  @Tag("BR-AUTH-26")
  @Tag("BR-AUTH-27")
  void aSessionOpenedBeforeTheDeactivationStopsWorkingOnTheNextRequest() throws Exception {
    String email = IdentityFixtures.email("race-after");
    IdentityFixtures fixtures = new IdentityFixtures(jdbc);
    UUID account = fixtures.student(email, PASSWORD);
    SignedInResult signedIn = signIn.signIn(email, PASSWORD);
    String token = codec.encode(signedIn.accountId(), signedIn.sessionId());

    fixtures.deactivate(account);

    assertThat(
            mvc.perform(get("/api/me").cookie(new Cookie(AuthCookies.ACCESS, token)))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(401);
  }
}
