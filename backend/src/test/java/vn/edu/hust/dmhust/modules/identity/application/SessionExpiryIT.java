package vn.edu.hust.dmhust.modules.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.application.session.SignedInResult;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.AuthCookies;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.MutableClock;
import vn.edu.hust.dmhust.support.MutableClockConfig;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * The 30-minute inactivity rule on the injectable clock (US-S1-F02-003; BR-AUTH-16 to 24). The
 * access token lives 10 minutes, so each request carries a token freshly issued for the session at
 * the current time, as a refresh would; only the session rule is under test.
 */
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
class SessionExpiryIT extends PostgresIT {

  private static final String PASSWORD = "a long passphrase";
  private static final Instant T0 = Instant.parse("2026-11-21T12:00:00Z");

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired MutableClock clock;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;

  private String email;

  @BeforeEach
  void aStudent() {
    clock.set(T0);
    email = IdentityFixtures.email("expiry");
    new IdentityFixtures(jdbc).student(email, PASSWORD);
  }

  @Test
  @Tag("AC-S1-F02-003-01")
  @Tag("BR-AUTH-16")
  @Tag("BR-AUTH-18")
  @Tag("BR-AUTH-19")
  @Tag("BR-AUTH-20")
  @Tag("BR-AUTH-75")
  void aRequestAt29m59sIsAcceptedAndOneAt30m01sWithoutActivityIsNotAndNeverAgain()
      throws Exception {
    SignedInResult accepted = signIn.signIn(email, PASSWORD);
    SignedInResult idle = signIn.signIn(email, PASSWORD);

    clock.set(T0.plus(Duration.ofMinutes(29)).plusSeconds(59));
    assertThat(status(accepted, false)).isEqualTo(200);

    clock.set(T0.plus(Duration.ofMinutes(30)).plusSeconds(1));
    assertThat(status(idle, false)).isEqualTo(401);
    for (Duration later : new Duration[] {Duration.ofMinutes(31), Duration.ofHours(2)}) {
      clock.set(T0.plus(later));
      assertThat(status(idle, false)).as("dead at T+%s", later).isEqualTo(401);
    }
    // The accepted session's own timer restarted at 29:59.
    clock.set(T0.plus(Duration.ofMinutes(59)).plusSeconds(57));
    assertThat(status(accepted, false)).isEqualTo(200);
  }

  @Test
  @Tag("AC-S1-F02-003-02")
  @Tag("BR-AUTH-17")
  void onlyBackgroundRequestsForThirtyMinutesLetTheSessionExpire() throws Exception {
    SignedInResult session = signIn.signIn(email, PASSWORD);
    for (int minute = 5; minute <= 25; minute += 5) {
      clock.set(T0.plus(Duration.ofMinutes(minute)));
      assertThat(status(session, true)).as("background at %d min", minute).isEqualTo(200);
    }
    clock.set(T0.plus(Duration.ofMinutes(29)).plusSeconds(59));
    assertThat(status(session, true)).isEqualTo(200);

    clock.set(T0.plus(Duration.ofMinutes(30)).plusSeconds(1));
    assertThat(status(session, true)).isEqualTo(401);
    assertThat(status(session, false)).as("an ordinary request cannot revive it").isEqualTo(401);
  }

  @Test
  @Tag("AC-S1-F02-003-03")
  @Tag("BR-AUTH-21")
  @Tag("BR-AUTH-22")
  @Tag("BR-AUTH-24")
  void twoSessionsKeepTheirOwnTimers() throws Exception {
    SignedInResult first = signIn.signIn(email, PASSWORD);
    clock.set(T0.plus(Duration.ofMinutes(20)));
    SignedInResult second = signIn.signIn(email, PASSWORD);

    clock.set(T0.plus(Duration.ofMinutes(30)).plusSeconds(1));
    assertThat(status(first, false)).isEqualTo(401);
    assertThat(status(second, false)).isEqualTo(200);
  }

  @Test
  @Tag("AC-S1-F02-003-12")
  @Tag("BR-AUTH-17")
  void activityEvery29MinutesKeepsASessionForTwelveHours() throws Exception {
    SignedInResult session = signIn.signIn(email, PASSWORD);
    Instant end = T0.plus(Duration.ofHours(12));
    Instant at = T0;
    while (at.isBefore(end)) {
      at = at.plus(Duration.ofMinutes(29));
      clock.set(at);
      assertThat(status(session, false)).as("at %s", at).isEqualTo(200);
    }
  }

  private int status(SignedInResult session, boolean background) throws Exception {
    String token = codec.encode(session.accountId(), session.sessionId());
    MockHttpServletRequestBuilder request =
        get("/api/me").cookie(new Cookie(AuthCookies.ACCESS, token));
    if (background) {
      request.header("X-Background-Request", "true");
    }
    return mvc.perform(request).andReturn().getResponse().getStatus();
  }
}
