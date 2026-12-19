package vn.edu.hust.dmhust.modules.application.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;

/** S2-F13 T037: two simultaneous submissions of one student (AC-S2-F13-002-07). */
class ApplicationSubmitRaceIT extends ApplicationWebIT {

  @Test
  @Tag("AC-S2-F13-002-07")
  void exactlyOneOfTwoSimultaneousSubmissionsSucceeds() throws Exception {
    Student student = eligibleStudent();
    UUID intake = openIntake();
    CountDownLatch start = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      List<Future<Response>> calls = new ArrayList<>();
      for (int i = 0; i < 2; i++) {
        calls.add(
            pool.submit(() -> {
              start.await();
              return submit(student, submitJson(intake));
            }));
      }
      start.countDown();
      List<Integer> statuses = new ArrayList<>();
      List<String> codes = new ArrayList<>();
      for (Future<Response> call : calls) {
        Response r = call.get(30, TimeUnit.SECONDS);
        statuses.add(r.status());
        if (r.status() != 201) {
          codes.add(r.errorCode());
        }
      }
      assertThat(statuses).containsExactlyInAnyOrder(201, 409);
      assertThat(codes).singleElement().isIn("APPLICATION_ACTIVE_EXISTS", "CONCURRENT_RETRY");
      assertThat(applications(student.id())).isEqualTo(1);
    } finally {
      pool.shutdownNow();
    }
  }
}
