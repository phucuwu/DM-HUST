package vn.edu.hust.dmhust.modules.accommodation.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.accommodation.application.AccommodationAudit;
import vn.edu.hust.dmhust.modules.accommodation.support.AccommodationWebIT;
import vn.edu.hust.dmhust.platform.persistence.lock.TransactionKeyLock;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * S2-F14 T044: when the per-student key is held past the platform {@code lock_timeout} (5000 ms,
 * {@code application.yml}), S-3 and S-4 answer {@code 409 CONCURRENT_RETRY} (http-api.md §3 "Errors
 * (student)") and nothing is written: no request row changes and no audit row of the command
 * exists. The S1 commands have no retry wrapper ({@code AuditedOperations} owns the transaction),
 * so the waiter fails once, at the timeout.
 */
class CancellationRequestContentionIT extends AccommodationWebIT {

  private static final String KEY = "student-residency";

  @Autowired private TransactionKeyLock keyLock;
  @Autowired private PlatformTransactionManager transactions;

  @Test
  @Tag("AC-S2-F14-004-01")
  void aSubmitWaitingPastTheLockTimeoutIsAConcurrentRetryAndWritesNothing() throws Exception {
    Session student = students.approved("acc-contention-submit");
    UUID assignment = fixtures.allocated(student.accountId());
    long auditBefore =
        fixtures.auditRowsBy(
            AccommodationAudit.CANCELLATION_REQUEST_SUBMITTED, student.accountId());

    Response response =
        whileKeyHeld(
            student.accountId(),
            () ->
                call(
                    HttpMethod.POST,
                    "/api/me/room-assignments/" + assignment + "/cancellation-requests",
                    student,
                    Map.of("reason", "contention")));

    assertThat(response.status()).isEqualTo(409);
    assertThat(response.errorCode()).isEqualTo("CONCURRENT_RETRY");
    assertThat(fixtures.requests(assignment)).isZero();
    assertThat(
            fixtures.auditRowsBy(
                AccommodationAudit.CANCELLATION_REQUEST_SUBMITTED, student.accountId()))
        .as("no SUCCESS or REJECTED row for a command that never ran")
        .isEqualTo(auditBefore);
  }

  @Test
  @Tag("AC-S2-F14-004-03")
  void aWithdrawWaitingPastTheLockTimeoutIsAConcurrentRetryAndLeavesTheRequestPending()
      throws Exception {
    Session student = students.approved("acc-contention-withdraw");
    UUID assignment = fixtures.allocated(student.accountId());
    UUID request = fixtures.request(assignment, "PENDING", clock.instant(), null);
    long auditBefore =
        fixtures.auditRowsBy(
            AccommodationAudit.CANCELLATION_REQUEST_WITHDRAWN, student.accountId());

    Response response =
        whileKeyHeld(
            student.accountId(),
            () ->
                call(
                    HttpMethod.POST,
                    "/api/me/cancellation-requests/" + request + "/withdraw",
                    student,
                    null));

    assertThat(response.status()).isEqualTo(409);
    assertThat(response.errorCode()).isEqualTo("CONCURRENT_RETRY");
    assertThat(
            jdbc.queryForObject(
                "SELECT status FROM cancellation_request WHERE id = ?", String.class, request))
        .isEqualTo("PENDING");
    assertThat(
            fixtures.auditRowsBy(
                AccommodationAudit.CANCELLATION_REQUEST_WITHDRAWN, student.accountId()))
        .as("no SUCCESS or REJECTED row for a command that never ran")
        .isEqualTo(auditBefore);
  }

  /** Holds the student's key in another transaction while {@code call} runs, then releases it. */
  private Response whileKeyHeld(UUID student, Call call) throws Exception {
    CountDownLatch held = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    ExecutorService pool = Executors.newSingleThreadExecutor();
    try {
      Future<?> holder =
          pool.submit(() ->
              new TransactionTemplate(transactions)
                  .executeWithoutResult(s -> {
                    keyLock.lock(KEY, student);
                    held.countDown();
                    try {
                      assertThat(release.await(30, TimeUnit.SECONDS)).isTrue();
                    } catch (InterruptedException e) {
                      Thread.currentThread().interrupt();
                      throw new IllegalStateException(e);
                    }
                  }));
      assertThat(held.await(5, TimeUnit.SECONDS)).isTrue();

      Response response = call.run();

      release.countDown();
      holder.get(10, TimeUnit.SECONDS);
      return response;
    } finally {
      release.countDown();
      pool.shutdownNow();
    }
  }

  @FunctionalInterface
  private interface Call {
    Response run() throws Exception;
  }
}
