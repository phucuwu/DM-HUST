package vn.edu.hust.dmhust.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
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
import org.springframework.mock.web.MockHttpServletResponse;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** S1-F03 T021: corrections racing each other and the student's own phone update, 50 runs each. */
class CorrectionConcurrencyIT extends StudentApiIT {

  private static final int RUNS = 50;

  private static <A, B> List<Object> race(Callable<A> first, Callable<B> second) throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      CountDownLatch start = new CountDownLatch(1);
      Future<A> a =
          pool.submit(() -> {
            start.await();
            return first.call();
          });
      Future<B> b =
          pool.submit(() -> {
            start.await();
            return second.call();
          });
      start.countDown();
      return List.of(a.get(30, TimeUnit.SECONDS), b.get(30, TimeUnit.SECONDS));
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  @Tag("AC-S1-F03-002-07")
  @Tag("BR-AUTH-143")
  @Tag("BR-AUTH-146")
  void twoAdministratorsGivingTwoAccountsTheSameEmailCannotBothSucceed() throws Exception {
    Session admin1 = fx.administrator();
    Session admin2 = fx.staff(RoleCode.SYSTEM_ADMINISTRATOR);
    Session a = fx.approved("race-a");
    Session b = fx.approved("race-b");
    for (int run = 0; run < RUNS; run++) {
      String email = "new-" + UUID.randomUUID() + "@x.test";
      Map<String, Object> toA = body(a.accountId(), email);
      Map<String, Object> toB = body(b.accountId(), email.toUpperCase());

      List<Object> results =
          race(
              () -> patch("/api/admin/students/" + a.accountId(), admin1, toA),
              () -> patch("/api/admin/students/" + b.accountId(), admin2, toB));

      MockHttpServletResponse first = (MockHttpServletResponse) results.get(0);
      MockHttpServletResponse second = (MockHttpServletResponse) results.get(1);
      List<Integer> statuses = List.of(first.getStatus(), second.getStatus());
      assertThat(statuses).as("run %d", run).containsExactlyInAnyOrder(200, 409);
      MockHttpServletResponse loser = first.getStatus() == 409 ? first : second;
      assertThat(code(loser)).isEqualTo("EMAIL_ALREADY_USED");
      Long holders =
          jdbc.queryForObject(
              "SELECT count(*) FROM account_directory WHERE lower(login_email) = lower(?)",
              Long.class,
              email);
      assertThat(holders).as("run %d", run).isEqualTo(1);
    }
  }

  @Test
  @Tag("AC-S1-F03-002-10")
  void thePhoneUpdateAndACorrectionOfOneVersionEndAsOneSerialOrder() throws Exception {
    Session admin = fx.administrator();
    for (int run = 0; run < RUNS; run++) {
      Map<String, Object> profile =
          vn.edu.hust.dmhust.modules.student.StudentFixtures.profile("Race " + run);
      Session student = fx.approved("phone-race", profile);
      long version = fx.version(student.accountId());
      Map<String, Object> phone = new LinkedHashMap<>(profile);
      phone.put("phone", "0900000" + String.format("%03d", run));
      Map<String, Object> correction = new LinkedHashMap<>();
      correction.put("version", version);
      correction.put("faculty", "School of Physics " + run);

      List<Object> results =
          race(
              () -> put("/api/me/student-profile", student, phone),
              () -> patch("/api/admin/students/" + student.accountId(), admin, correction));

      int byStudent = ((MockHttpServletResponse) results.get(0)).getStatus();
      MockHttpServletResponse byAdmin = (MockHttpServletResponse) results.get(1);
      Map<String, Object> row = studentRow(student.accountId());
      if (byAdmin.getStatus() == 200) {
        // the correction first: the student's form still carries the old faculty and is refused
        assertThat(byStudent).as("run %d", run).isEqualTo(403);
        assertThat(row.get("faculty")).isEqualTo("School of Physics " + run);
        assertThat(row.get("phone")).isEqualTo(profile.get("phone"));
      } else {
        // the phone update first: the correction carries a stale version
        assertThat(byAdmin.getStatus()).as("run %d", run).isEqualTo(409);
        assertThat(code(byAdmin)).isEqualTo("PROFILE_VERSION_CONFLICT");
        assertThat(byStudent).isEqualTo(200);
        assertThat(row.get("phone")).isEqualTo(phone.get("phone"));
        assertThat(row.get("faculty")).isEqualTo(profile.get("faculty"));
      }
    }
  }

  private Map<String, Object> body(UUID account, String email) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("version", fx.version(account));
    body.put("email", email);
    return body;
  }
}
