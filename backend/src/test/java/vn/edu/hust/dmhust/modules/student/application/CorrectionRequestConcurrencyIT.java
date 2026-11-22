package vn.edu.hust.dmhust.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.edu.hust.dmhust.modules.student.application.CorrectionRequestIT.OWN;
import static vn.edu.hust.dmhust.modules.student.application.CorrectionRequestIT.QUEUE;
import static vn.edu.hust.dmhust.modules.student.application.CorrectionRequestIT.changes;
import static vn.edu.hust.dmhust.modules.student.application.CorrectionRequestIT.request;

import java.util.ArrayList;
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

/** S1-F03 T042: parallel submissions and parallel decisions, 50 runs each. */
class CorrectionRequestConcurrencyIT extends StudentApiIT {

  private static final int RUNS = 50;

  private static List<MockHttpServletResponse> race(
      Callable<MockHttpServletResponse> first, Callable<MockHttpServletResponse> second)
      throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      CountDownLatch start = new CountDownLatch(1);
      List<Future<MockHttpServletResponse>> futures = new ArrayList<>();
      for (Callable<MockHttpServletResponse> call : List.of(first, second)) {
        futures.add(
            pool.submit(() -> {
              start.await();
              return call.call();
            }));
      }
      start.countDown();
      List<MockHttpServletResponse> results = new ArrayList<>();
      for (Future<MockHttpServletResponse> future : futures) {
        results.add(future.get(30, TimeUnit.SECONDS));
      }
      return results;
    } finally {
      pool.shutdownNow();
    }
  }

  private long open(UUID account) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM profile_correction_request WHERE account_id = ? AND status = 'OPEN'",
        Long.class,
        account);
  }

  @Test
  @Tag("AC-S1-F03-008-03")
  void ofTwoParallelSubmissionsExactlyOneIsStoredAndAThirdIsRefused() throws Exception {
    for (int run = 0; run < RUNS; run++) {
      Session student = fx.approved("parallel-ask");
      Map<String, Object> body = request(changes("faculty", "Run " + run), "reason");

      List<MockHttpServletResponse> results =
          race(() -> post(OWN, student, body), () -> post(OWN, student, body));

      List<Integer> statuses = results.stream().map(MockHttpServletResponse::getStatus).toList();
      assertThat(statuses).as("run %d", run).containsExactlyInAnyOrder(201, 409);
      MockHttpServletResponse refused =
          results.get(0).getStatus() == 409 ? results.get(0) : results.get(1);
      assertThat(code(refused)).isEqualTo("CORRECTION_REQUEST_ALREADY_OPEN");
      assertThat(open(student.accountId())).isEqualTo(1);

      MockHttpServletResponse third = post(OWN, student, body);
      assertThat(third.getStatus()).isEqualTo(409);
      assertThat(code(third)).isEqualTo("CORRECTION_REQUEST_ALREADY_OPEN");
    }
  }

  @Test
  @Tag("AC-S1-F03-008-10")
  void ofTwoParallelDecisionsExactlyOneTakesEffect() throws Exception {
    Session admin1 = fx.administrator();
    Session admin2 = fx.staff(RoleCode.SYSTEM_ADMINISTRATOR);
    for (int run = 0; run < RUNS; run++) {
      Session student = fx.approved("parallel-decide");
      MockHttpServletResponse created =
          post(OWN, student, request(changes("faculty", "Decided " + run), "reason"));
      UUID id = UUID.fromString(data(created).get("requestId").asText());
      boolean bothApprove = run % 2 == 0;

      List<MockHttpServletResponse> results =
          race(
              () -> post(QUEUE + "/" + id + "/approve", admin1, null),
              () ->
                  bothApprove
                      ? post(QUEUE + "/" + id + "/approve", admin2, null)
                      : post(QUEUE + "/" + id + "/reject", admin2, Map.of("reason", "No")));

      List<Integer> statuses = results.stream().map(MockHttpServletResponse::getStatus).toList();
      assertThat(statuses).as("run %d", run).containsExactlyInAnyOrder(200, 409);
      MockHttpServletResponse refused =
          results.get(0).getStatus() == 409 ? results.get(0) : results.get(1);
      assertThat(code(refused)).isEqualTo("CORRECTION_REQUEST_STATE_CONFLICT");
      String status =
          jdbc.queryForObject(
              "SELECT status FROM profile_correction_request WHERE id = ?", String.class, id);
      long decisions =
          audits("CORRECTION_REQUEST_APPROVED", student.accountId())
              + audits("CORRECTION_REQUEST_REJECTED", student.accountId());
      assertThat(decisions).as("run %d", run).isEqualTo(1);
      Object faculty = studentRow(student.accountId()).get("faculty");
      if (status.equals("APPROVED")) {
        assertThat(faculty).isEqualTo("Decided " + run);
        assertThat(audits("PROFILE_CORRECTED", student.accountId())).isEqualTo(1);
      } else {
        assertThat(status).isEqualTo("REJECTED");
        assertThat(faculty).isEqualTo("School of ICT");
        assertThat(audits("PROFILE_CORRECTED", student.accountId())).isZero();
      }
    }
  }
}
