package vn.edu.hust.dmhust.modules.application.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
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
import vn.edu.hust.dmhust.modules.application.application.review.ManageReviewHandler;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;
import vn.edu.hust.dmhust.modules.application.support.Race;

/** S2-F13 T061: a student edit and a staff approval of the same revision run together. */
class ApplicationReviewRaceIT extends ApplicationWebIT {

  @Autowired ManageReviewHandler reviews;

  @Test
  @Tag("AC-S2-F13-004-07")
  @Tag("AC-S2-F13-005-07")
  void exactlyOneOfAnEditAndAnApprovalOfTheSameRevisionCommits() throws Exception {
    for (int round = 0; round < 5; round++) {
      Student student = eligibleStudent();
      Response s = submitted(student, openIntake());
      CountDownLatch start = new CountDownLatch(1);
      ExecutorService pool = Executors.newFixedThreadPool(2);
      try {
        List<Callable<Response>> actions =
            List.of(
                () -> edit(student, s.id(), editJson(1, STAY_START, STAY_END)),
                () -> approve(s.id(), 1, 0, 0));
        List<Future<Response>> calls = new ArrayList<>();
        for (Callable<Response> action : actions) {
          calls.add(
              pool.submit(() -> {
                start.await();
                return action.call();
              }));
        }
        start.countDown();
        List<Integer> statuses = new ArrayList<>();
        for (Future<Response> call : calls) {
          Response r = call.get(30, TimeUnit.SECONDS);
          statuses.add(r.status());
          if (r.status() != 200) {
            assertThat(r.errorCode()).isEqualTo("APPLICATION_REVISION_CHANGED");
          }
        }
        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        boolean approved = reviews(s.id()) == 1;
        assertThat(status(s.id())).isEqualTo(approved ? "APPROVED" : "SUBMITTED");
        assertThat(
                count("SELECT count(*) FROM application_revision WHERE application_id = ?", s.id()))
            .isEqualTo(approved ? 1 : 2);
      } finally {
        pool.shutdownNow();
      }
    }
  }

  @Test
  @Tag("AC-S2-F13-005-07")
  void anApprovalAndARejectionOfTheSameRevisionGiveOneDecision() throws Exception {
    for (int round = 0; round < 5; round++) {
      Response s = submitted(eligibleStudent(), openIntake());
      List<Callable<Response>> actions =
          List.of(() -> approve(s.id(), 1, 0, 0), () -> reject(s.id(), 1, "Thiếu giấy tờ"));

      List<Response> results = Race.run(actions);

      assertThat(results).extracting(Response::status).containsExactlyInAnyOrder(200, 409);
      results.stream()
          .filter(r -> r.status() == 409)
          .forEach(r -> assertThat(r.errorCode()).isEqualTo("APPLICATION_REVISION_CHANGED"));
      assertThat(reviews(s.id())).isEqualTo(1);
    }
  }

  @Test
  @Tag("AC-S2-F13-005-08")
  void theDeadlineRejectionAndAWithdrawalTogetherLeaveOneOutcome() throws Exception {
    for (int round = 0; round < 5; round++) {
      UUID intake = openIntake();
      Student student = eligibleStudent();
      Response s = submitted(student, intake);
      closeWindow(intake, NOW.minusSeconds(8 * 86_400), NOW.minusSeconds(3_600));
      List<Callable<Object>> actions =
          List.of(() -> reviews.rejectOverdue(100), () -> withdraw(student, s.id(), 1, null));

      List<Object> results = Race.run(actions);

      Response withdrawal = (Response) results.get(1);
      if (status(s.id()).equals("WITHDRAWN")) {
        assertThat(withdrawal.status()).isEqualTo(200);
        assertThat(reviews(s.id())).isZero();
      } else {
        assertThat(status(s.id())).isEqualTo("REJECTED");
        assertThat(withdrawal.errorCode()).isEqualTo("APPLICATION_REVISION_CHANGED");
        assertThat(reviews(s.id())).isEqualTo(1);
      }
    }
  }
}
