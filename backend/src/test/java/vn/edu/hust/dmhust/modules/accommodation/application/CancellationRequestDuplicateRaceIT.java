package vn.edu.hust.dmhust.modules.accommodation.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.accommodation.application.cancellationrequest.ManageCancellationRequestHandler;
import vn.edu.hust.dmhust.modules.accommodation.support.AccommodationIT;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.persistence.lock.TransactionKeyLock;
import vn.edu.hust.dmhust.support.LockWaits;
import vn.edu.hust.dmhust.support.Race;

/**
 * S2-F14 T019: concurrent submits on one assignment leave exactly one PENDING request
 * (AC-S2-F14-004-01, constitution §V). The per-student key serializes them; the partial unique
 * index is the second guard.
 */
class CancellationRequestDuplicateRaceIT extends AccommodationIT {

  @Autowired private ManageCancellationRequestHandler handler;
  @Autowired private TransactionKeyLock keyLock;
  @Autowired private PlatformTransactionManager transactions;

  @Test
  @Tag("AC-S2-F14-004-01")
  void twoConcurrentSubmitsLeaveExactlyOnePendingRequest() {
    for (int i = 0; i < 20; i++) {
      UUID student = fixtures.student();
      UUID assignment = fixtures.allocated(student);
      ConcurrentLinkedQueue<Object> outcomes = new ConcurrentLinkedQueue<>();
      Runnable side =
          () -> {
            try {
              outcomes.add(asStudent(student, () -> handler.submit(assignment, "race")));
            } catch (DomainException refused) {
              outcomes.add(refused.code());
            }
          };

      Race.run(side, side);

      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM cancellation_request"
                      + " WHERE assignment_id = ? AND status = 'PENDING'",
                  Long.class,
                  assignment))
          .as("repetition %d", i)
          .isEqualTo(1);
      assertThat(outcomes).as("repetition %d", i).hasSize(2);
      assertThat(outcomes.stream().filter(String.class::isInstance).toList())
          .as("repetition %d: one refusal, with the business code", i)
          .containsExactly("CANCELLATION_REQUEST_PENDING");
    }
  }

  @Test
  @Tag("AC-S2-F14-004-01")
  void theStudentKeySerializesASubmit() throws Exception {
    UUID student = fixtures.student();
    UUID assignment = fixtures.allocated(student);
    CountDownLatch held = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      Future<?> holder =
          pool.submit(() ->
              new TransactionTemplate(transactions)
                  .executeWithoutResult(s -> {
                    keyLock.lock("student-residency", student);
                    held.countDown();
                    try {
                      assertThat(release.await(5, TimeUnit.SECONDS)).isTrue();
                    } catch (InterruptedException e) {
                      Thread.currentThread().interrupt();
                      throw new IllegalStateException(e);
                    }
                  }));
      assertThat(held.await(5, TimeUnit.SECONDS)).isTrue();

      Future<?> submit =
          pool.submit(() -> asStudent(student, () -> handler.submit(assignment, "x")));
      LockWaits.awaitWaiters(jdbc, 1);
      assertThat(submit.isDone()).isFalse();
      assertThat(fixtures.requests(assignment)).isZero();

      release.countDown();
      holder.get(5, TimeUnit.SECONDS);
      submit.get(5, TimeUnit.SECONDS);
      assertThat(fixtures.requests(assignment)).isEqualTo(1);
    } finally {
      release.countDown();
      pool.shutdownNow();
    }
  }
}
