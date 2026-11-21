package vn.edu.hust.dmhust.modules.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.AuthCookies;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.PasswordHasher;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.dmhust.support.TestSessions;

/**
 * T091 (SC-004): 20 concurrent sign-ins, then 20 concurrent {@code getMe} and 20 concurrent profile
 * submissions, on the Testcontainers database, with the production Argon2id parameters. Each p95 is
 * printed; the targets are sign-in under 500 ms and the others under 200 ms. A miss is reported as
 * NOT MET with the figure; the hash parameters are never lowered to pass. Tagged {@code
 * performance}: excluded from the default {@code verify}, run with {@code -Ddms.it.excludedGroups=
 * -Dit.test=SignInPerformanceIT}.
 */
@AutoConfigureMockMvc
@Tag("performance")
class SignInPerformanceIT extends PostgresIT {

  private static final int USERS = 20;

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;
  @Autowired PasswordHasher hasher;

  @Test
  void p95LatenciesMeetTheTargets() throws Exception {
    List<String> emails = new ArrayList<>();
    IdentityFixtures fixtures = new IdentityFixtures(jdbc);
    for (int i = 0; i < USERS; i++) {
      String email = IdentityFixtures.email("perf");
      fixtures.student(email, TestSessions.PASSWORD);
      emails.add(email);
    }
    // One warm-up request per path, so class loading is not measured.
    login(emails.get(0));

    // Uncontended baseline: the same calls one at a time, to separate the work from the waiting.
    long hashOnly =
        median(5, () -> hasher.matches(TestSessions.PASSWORD, storedHash(emails.get(0))));
    long signInAlone = median(5, () -> login(emails.get(1)));
    Cookie alone = login(emails.get(2));
    long submitAlone =
        median(
            5,
            () ->
                perform(
                    put("/api/me/student-profile")
                        .with(csrf())
                        .cookie(alone)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                            json.writeValueAsString(
                                Map.of(
                                    "studentId",
                                    "B" + UUID.randomUUID().toString().substring(0, 12),
                                    "fullName",
                                    "Baseline")))));
    System.out.printf(
        "SC-004 uncontended median (ms): password verify %d, sign-in %d, profile submission %d%n",
        hashOnly, signInAlone, submitAlone);

    List<Cookie> cookies = Collections.synchronizedList(new ArrayList<>());
    long signIn =
        p95(
            emails.stream()
                .<Callable<Void>>map(email ->
                    () -> {
                      cookies.add(login(email));
                      return null;
                    })
                .toList());
    long me =
        p95(
            cookies.stream()
                .<Callable<Void>>map(cookie ->
                    () -> {
                      assertThat(perform(get("/api/me").cookie(cookie))).isEqualTo(200);
                      return null;
                    })
                .toList());
    long submit =
        p95(
            cookies.stream()
                .<Callable<Void>>map(cookie ->
                    () -> {
                      assertThat(
                              perform(
                                  put("/api/me/student-profile")
                                      .with(csrf())
                                      .cookie(cookie)
                                      .contentType(MediaType.APPLICATION_JSON)
                                      .content(
                                          json.writeValueAsString(
                                              Map.of(
                                                  "studentId",
                                                  "P"
                                                      + UUID.randomUUID()
                                                          .toString()
                                                          .substring(0, 12),
                                                  "fullName",
                                                  "Perf Student")))))
                          .isEqualTo(200);
                      return null;
                    })
                .toList());

    System.out.printf(
        "SC-004 p95 (ms): sign-in %d (target 500), getMe %d (target 200), profile submission %d"
            + " (target 200)%n",
        signIn, me, submit);
    assertThat(signIn).as("sign-in p95 ms").isLessThan(500);
    assertThat(me).as("getMe p95 ms").isLessThan(200);
    assertThat(submit).as("profile submission p95 ms").isLessThan(200);
  }

  private Cookie login(String email) throws Exception {
    var response =
        mvc.perform(
                post("/api/auth/login")
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        json.writeValueAsString(
                            Map.of("email", email, "password", TestSessions.PASSWORD))))
            .andReturn()
            .getResponse();
    assertThat(response.getStatus()).isEqualTo(200);
    return new Cookie(AuthCookies.ACCESS, response.getCookie(AuthCookies.ACCESS).getValue());
  }

  private String storedHash(String email) {
    return jdbc.queryForObject(
        "SELECT password_hash FROM user_account WHERE login_email = ?", String.class, email);
  }

  private static long median(int runs, Callable<?> call) throws Exception {
    List<Long> times = new ArrayList<>();
    for (int i = 0; i < runs; i++) {
      long begin = System.nanoTime();
      call.call();
      times.add(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - begin));
    }
    Collections.sort(times);
    return times.get(runs / 2);
  }

  private int perform(MockHttpServletRequestBuilder request) throws Exception {
    return mvc.perform(request).andReturn().getResponse().getStatus();
  }

  /** Runs every task at once from a latch and returns the p95 of their durations in ms. */
  private static long p95(List<Callable<Void>> tasks) throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
    try {
      CountDownLatch start = new CountDownLatch(1);
      List<Future<Long>> timings = new ArrayList<>();
      for (Callable<Void> task : tasks) {
        timings.add(
            pool.submit(() -> {
              start.await();
              long begin = System.nanoTime();
              task.call();
              return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - begin);
            }));
      }
      start.countDown();
      List<Long> durations = new ArrayList<>();
      for (Future<Long> timing : timings) {
        durations.add(timing.get(120, TimeUnit.SECONDS));
      }
      Collections.sort(durations);
      int index = (int) Math.ceil(0.95 * durations.size()) - 1;
      return durations.get(index);
    } finally {
      pool.shutdownNow();
    }
  }
}
