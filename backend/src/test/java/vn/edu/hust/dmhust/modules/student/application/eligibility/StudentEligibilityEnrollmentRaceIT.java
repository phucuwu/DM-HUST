package vn.edu.hust.dmhust.modules.student.application.eligibility;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility.Enrollment;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility.Facts;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.StudentProfileWriteRepository;
import vn.edu.hust.dmhust.support.LockWaits;
import vn.edu.hust.dmhust.support.Race;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * S2-F12 T013, quickstart slice S1 scenario 11: an administrator's enrollment correction serializes
 * with the locked read of contract C-01, in both orders and when both start together.
 */
class StudentEligibilityEnrollmentRaceIT extends StudentApiIT {

  private static final int RUNS = 20;

  @Autowired private StudentEligibility eligibility;
  @Autowired private StudentProfileWriteRepository profileWrites;
  @Autowired private PlatformTransactionManager transactions;

  private TransactionTemplate tx;

  @BeforeEach
  void transactions() {
    tx = new TransactionTemplate(transactions);
  }

  @Test
  @Tag("AC-S2-F12-009-03")
  void aCorrectionWaitsForAHeldLockedReadWhichSawStudying() throws Exception {
    Session admin = fx.administrator();
    UUID target = fx.approved("enrol-read-first").accountId();
    Map<String, Object> correction = onLeave(target);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    CountDownLatch locked = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    try {
      Future<Facts> reader =
          pool.submit(held(locked, release, () -> eligibility.readLocked(target)));
      assertThat(locked.await(5, TimeUnit.SECONDS)).isTrue();

      Future<MockHttpServletResponse> corrected =
          pool.submit(() -> patch("/api/students/" + target, admin, correction));
      LockWaits.awaitWaiters(jdbc, 1);
      assertThat(corrected).as("correction while the read holds its locks").isNotDone();

      release.countDown();
      assertThat(reader.get(10, TimeUnit.SECONDS).enrollment()).contains(Enrollment.STUDYING);
      MockHttpServletResponse response = corrected.get(10, TimeUnit.SECONDS);
      assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
      assertThat(eligibility.read(target).enrollment()).contains(Enrollment.ON_LEAVE);
    } finally {
      release.countDown();
      pool.shutdownNow();
    }
  }

  @Test
  @Tag("AC-S2-F12-009-03")
  void aLockedReadWaitsForAHeldCorrectionAndSeesOnLeave() throws Exception {
    UUID admin = fx.administrator().accountId();
    UUID target = fx.approved("enrol-correct-first").accountId();
    ExecutorService pool = Executors.newFixedThreadPool(2);
    CountDownLatch locked = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    try {
      // The row-lock steps of the administrator correction (ManageStudentHandler), held open.
      Future<Object> correction =
          pool.submit(
              held(
                  locked,
                  release,
                  () -> {
                    profileWrites.lock(target);
                    profileWrites.correct(
                        target, Map.of("enrollmentStatus", "ON_LEAVE"), admin, Instant.now());
                    return null;
                  }));
      assertThat(locked.await(5, TimeUnit.SECONDS)).isTrue();

      Future<Facts> reader = pool.submit(() -> tx.execute(s -> eligibility.readLocked(target)));
      LockWaits.awaitWaiters(jdbc, 1);
      assertThat(reader).as("locked read while the correction holds the row").isNotDone();

      release.countDown();
      correction.get(10, TimeUnit.SECONDS);
      Facts facts = reader.get(10, TimeUnit.SECONDS);
      assertThat(facts.enrollment()).contains(Enrollment.ON_LEAVE);
      assertThat(facts.eligibleForAccommodation()).isFalse();
    } finally {
      release.countDown();
      pool.shutdownNow();
    }
  }

  @Test
  @Tag("AC-S2-F12-009-03")
  void aCorrectionAndALockedReadStartedTogetherEndInOneSerialOrder() throws Exception {
    Session admin = fx.administrator();
    for (int run = 0; run < RUNS; run++) {
      UUID target = fx.approved("enrol-race").accountId();
      Map<String, Object> correction = onLeave(target);
      AtomicReference<Facts> read = new AtomicReference<>();
      AtomicReference<MockHttpServletResponse> corrected = new AtomicReference<>();

      // Race.run rethrows any failure of either side: a deadlock or lock timeout fails the test.
      Race.run(
          () -> read.set(tx.execute(s -> eligibility.readLocked(target))),
          () -> corrected.set(call(() -> patch("/api/students/" + target, admin, correction))));

      assertThat(corrected.get().getStatus())
          .as("run %d: %s", run, corrected.get().getContentAsString())
          .isEqualTo(200);
      Optional<Enrollment> seen = read.get().enrollment();
      assertThat(seen.orElseThrow())
          .as("run %d", run)
          .isIn(Enrollment.STUDYING, Enrollment.ON_LEAVE);
      assertThat(eligibility.read(target).enrollment()).contains(Enrollment.ON_LEAVE);
    }
  }

  private Map<String, Object> onLeave(UUID account) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("version", fx.version(account));
    body.put("enrollmentStatus", "ON_LEAVE");
    return body;
  }

  /** Runs {@code work} in a transaction that stays open until {@code release} opens. */
  private <T> Callable<T> held(CountDownLatch locked, CountDownLatch release, Supplier<T> work) {
    return () ->
        tx.execute(status -> {
          T result = work.get();
          locked.countDown();
          try {
            release.await(5, TimeUnit.SECONDS);
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
          }
          return result;
        });
  }

  private static <T> T call(Callable<T> request) {
    try {
      return request.call();
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }
}
