package vn.edu.hust.dmhust.modules.notification.application.delivery;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.identity.contract.AccountDirectory;
import vn.edu.hust.dmhust.modules.identity.contract.AccountStatusQuery;
import vn.edu.hust.dmhust.modules.notification.application.delivery.ManageDeliveryHandler.BatchResult;
import vn.edu.hust.dmhust.modules.notification.application.delivery.ManageDeliveryHandler.StopReason;
import vn.edu.hust.dmhust.modules.notification.application.delivery.port.NoticeEmailText;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeKind;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.modules.notification.domain.OwningTeam;
import vn.edu.hust.dmhust.modules.notification.domain.repository.write.DeliveryWriteRepository;
import vn.edu.hust.dmhust.modules.notification.support.NotificationIT;
import vn.edu.hust.dmhust.platform.mail.MailDeliveryException;
import vn.edu.hust.dmhust.platform.mail.MailDeliveryException.Failure;
import vn.edu.hust.dmhust.platform.mail.MailPort;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;
import vn.edu.hust.dmhust.support.MutableClock;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * Regression tests on real PostgreSQL 17 for delivery batching, DAILY_LIMIT storm prevention,
 * releasing DB connections/locks during SMTP I/O, circuit breaking, and lease-safe outcomes.
 */
class DeliveryResilienceIT extends NotificationIT {

  private static final Instant DAY = Instant.parse("2034-02-15T03:00:00Z");

  @Autowired private DeliveryWriteRepository deliveryWrites;
  @Autowired private AccountDirectory directory;
  @Autowired private AccountStatusQuery accounts;
  @Autowired private NoticeEmailText texts;
  @Autowired private PlatformTransactionManager transactions;
  @Autowired private DataSource dataSource;

  private MutableClock clock;
  private Session student;

  @BeforeEach
  void resetPending() throws Exception {
    jdbc.update(
        "UPDATE notice_delivery SET status = 'SUPPRESSED', next_attempt_at = NULL"
            + " WHERE status = 'PENDING'");
    jdbc.update(
        "DELETE FROM notification_job_lease WHERE job_key = ?",
        ManageDeliveryHandler.DELIVERY_LEASE_KEY);
    jdbc.update(
        "DELETE FROM notice_delivery WHERE sent_at >= ?", Timestamp.from(DAY.minusSeconds(3600)));
    clock = new MutableClock(DAY);
    student = fx.approved("res-" + UUID.randomUUID().toString().substring(0, 8));
  }

  @Test
  @Tag("AC-S2-F17-005-01")
  void dailyLimitStormStopsAfterOneBatchedPassAndHonorsQ7() {
    seedSentToday(student.accountId(), 2);
    seedPending(student.accountId(), 120, "LIM-STORM");
    CountingTxManager tx = new CountingTxManager(transactions);
    AtomicInteger sends = new AtomicInteger();
    ManageDeliveryHandler handler = handler(mail -> sends.incrementAndGet(), tx, 2);

    new DeliveryJobs(handler).deliver();

    assertThat(sends.get()).isZero();
    assertThat(tx.count.get()).isEqualTo(2);
    assertThat(countWhere("d.last_error_class = 'DAILY_LIMIT' AND d.attempts = 1")).isEqualTo(50);
    assertThat(countWhere("d.last_error_class IS NULL AND d.attempts = 0")).isEqualTo(70);
  }

  @Test
  @Tag("AC-S2-F17-003-01")
  @Tag("AC-S2-F17-005-01")
  @Tag("AC-S2-F17-005-05")
  void outcomeUpdatesAreBatchedIntoOneTransactionPerBatch() {
    seedPending(student.accountId(), 8, "BATCH");
    // Two deliveries for an unknown account should be SUPPRESSED in the same batched transaction.
    seedPending(UUID.randomUUID(), 2, "BATCH-SUP");
    CountingTxManager tx = new CountingTxManager(transactions);
    AtomicInteger seq = new AtomicInteger();
    MailPort mixed =
        mail -> {
          if (seq.incrementAndGet() <= 2) {
            throw new MailDeliveryException(Failure.REJECTED);
          }
        };
    ManageDeliveryHandler handler = handler(mixed, tx, 100);

    BatchResult result = handler.deliverBatch(50);

    assertThat(result.claimed()).isEqualTo(10);
    assertThat(result.sent()).isEqualTo(6);
    assertThat(result.failed()).isEqualTo(2);
    assertThat(result.suppressed()).isEqualTo(2);
    assertThat(result.released()).isZero();
    assertThat(tx.count.get()).isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F17-003-01")
  void noDatabaseTransactionOrConnectionIsHeldDuringMailSend() throws Exception {
    seedPending(student.accountId(), 2, "NO-TX");
    HikariDataSource hikari = dataSource.unwrap(HikariDataSource.class);
    AtomicBoolean txActiveDuringSend = new AtomicBoolean();
    AtomicInteger activeConnectionsDuringSend = new AtomicInteger(-1);
    MailPort probe =
        mail -> {
          txActiveDuringSend.set(TransactionSynchronizationManager.isActualTransactionActive());
          activeConnectionsDuringSend.set(hikari.getHikariPoolMXBean().getActiveConnections());
        };
    ManageDeliveryHandler handler = handler(probe, transactions, 100);

    new DeliveryJobs(handler).deliver();

    assertThat(txActiveDuringSend.get()).isFalse();
    assertThat(activeConnectionsDuringSend.get()).isZero();
  }

  @Test
  @Tag("AC-S2-F17-005-01")
  void consecutiveConnectFailuresTripCircuitBreakerAndReleaseRemainingRows() {
    seedPending(student.accountId(), 12, "CB-CONN");
    CountingTxManager tx = new CountingTxManager(transactions);
    AtomicInteger attempts = new AtomicInteger();
    MailPort down =
        mail -> {
          attempts.incrementAndGet();
          throw new MailDeliveryException(Failure.CONNECT);
        };
    ManageDeliveryHandler handler = handler(down, tx, 100);

    BatchResult result = handler.deliverBatch(50);

    assertThat(attempts.get()).isEqualTo(3);
    assertThat(tx.count.get()).isEqualTo(2);
    assertThat(result.stopRun()).isTrue();
    assertThat(result.stopReason()).isEqualTo(StopReason.CIRCUIT_OPEN);
    assertThat(result.failed()).isEqualTo(3);
    assertThat(result.released()).isEqualTo(9);
    assertThat(countWhere("d.last_error_class = 'CONNECT' AND d.attempts = 1")).isEqualTo(3);
    assertThat(countWhere("d.last_error_class IS NULL AND d.attempts = 0")).isEqualTo(9);
    List<Map<String, Object>> released =
        jdbc.queryForList(
            "SELECT d.next_attempt_at FROM notice_delivery d JOIN notice n ON n.id = d.notice_id"
                + " WHERE n.recipient_account_id = ? AND d.attempts = 0",
            student.accountId());
    assertThat(released)
        .allSatisfy(row ->
            assertThat(((Timestamp) row.get("next_attempt_at")).toInstant())
                .isEqualTo(DAY.plus(Duration.ofMinutes(1))));
  }

  @Test
  @Tag("AC-S2-F17-005-01")
  void notConfiguredAndAuthStopAfterFirstFailureAndReleaseRemainingRows() {
    for (Failure failure : List.of(Failure.NOT_CONFIGURED, Failure.AUTH)) {
      jdbc.update(
          "UPDATE notice_delivery SET status = 'SUPPRESSED', next_attempt_at = NULL"
              + " WHERE status = 'PENDING'");
      seedPending(student.accountId(), 5, "STOP-" + failure.name());
      AtomicInteger attempts = new AtomicInteger();
      ManageDeliveryHandler handler =
          handler(
              mail -> {
                attempts.incrementAndGet();
                throw new MailDeliveryException(failure);
              },
              transactions,
              100);

      BatchResult result = handler.deliverBatch(50);

      assertThat(attempts.get()).isEqualTo(1);
      assertThat(result.stopRun()).isTrue();
      assertThat(result.failed()).isEqualTo(1);
      assertThat(result.released()).isEqualTo(4);
      assertThat(result.stopReason().name()).isEqualTo(failure.name());
    }
  }

  @Test
  @Tag("AC-S2-F17-005-01")
  void batchDeadlineStopsBeforeLeaseExpiresAndReleasesRemainingRows() {
    seedPending(student.accountId(), 5, "DEADLINE");
    AtomicInteger attempts = new AtomicInteger();
    ManageDeliveryHandler handler =
        new ManageDeliveryHandler(
            deliveryWrites,
            directory,
            accounts,
            texts,
            mail -> {
              attempts.incrementAndGet();
              try {
                Thread.sleep(80);
              } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
              }
            },
            clock,
            new BusinessCalendar(clock),
            transactions,
            Duration.ofMinutes(5),
            100,
            3,
            Duration.ofMillis(50),
            Duration.ofMinutes(1));

    BatchResult result = handler.deliverBatch(50);

    assertThat(attempts.get()).isEqualTo(1);
    assertThat(result.stopRun()).isTrue();
    assertThat(result.stopReason()).isEqualTo(StopReason.DEADLINE);
    assertThat(result.sent()).isEqualTo(1);
    assertThat(result.released()).isEqualTo(4);
    assertThat(countWhere("d.status = 'PENDING' AND d.attempts = 0")).isEqualTo(4);
  }

  @Test
  @Tag("AC-S2-F17-005-01")
  void recipientRejectionsDoNotTripOutageCircuitBreaker() {
    seedPending(student.accountId(), 5, "REJECT");
    AtomicInteger attempts = new AtomicInteger();
    ManageDeliveryHandler handler =
        handler(
            mail -> {
              attempts.incrementAndGet();
              throw new MailDeliveryException(Failure.REJECTED);
            },
            transactions,
            100);

    BatchResult result = handler.deliverBatch(50);

    assertThat(attempts.get()).isEqualTo(5);
    assertThat(result.failed()).isEqualTo(5);
    assertThat(result.released()).isZero();
    assertThat(result.stopReason()).isEqualTo(StopReason.PARTIAL);
  }

  @Test
  @Tag("AC-S2-F17-003-01")
  void reclaimedRowIsNotOverwrittenByStaleBatchWrite() {
    seedPending(student.accountId(), 1, "STALE");
    MailPort hijackLease =
        mail ->
            jdbc.update(
                "UPDATE notice_delivery SET version = version + 1, last_error_class = 'RECLAIMED'"
                    + " WHERE notice_id IN (SELECT id FROM notice WHERE recipient_account_id = ?)",
                student.accountId());
    ManageDeliveryHandler handler = handler(hijackLease, transactions, 100);

    handler.deliverBatch(50);

    Map<String, Object> row =
        jdbc.queryForMap(
            "SELECT status, last_error_class, attempts FROM notice_delivery d"
                + " JOIN notice n ON n.id = d.notice_id WHERE n.recipient_account_id = ?",
            student.accountId());
    assertThat(row)
        .containsEntry("status", "PENDING")
        .containsEntry("last_error_class", "RECLAIMED")
        .containsEntry("attempts", 0);
  }

  @Test
  @Tag("AC-S2-F17-003-01")
  @Tag("AC-S2-F17-005-01")
  void concurrentWorkersDoNotExceedDailyLimit() throws Exception {
    seedPending(student.accountId(), 5, "CONC-LIM");
    CountDownLatch enteredSend = new CountDownLatch(1);
    CountDownLatch allowProceed = new CountDownLatch(1);
    AtomicInteger sent = new AtomicInteger();
    ManageDeliveryHandler workerA =
        handler(
            mail -> {
              if (sent.incrementAndGet() == 1) {
                enteredSend.countDown();
                try {
                  allowProceed.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                  Thread.currentThread().interrupt();
                }
              }
            },
            transactions,
            2);
    ManageDeliveryHandler workerB = handler(mail -> sent.incrementAndGet(), transactions, 2);

    try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
      Future<BatchResult> first = pool.submit(() -> workerA.deliverBatch(50));
      assertThat(enteredSend.await(5, TimeUnit.SECONDS)).isTrue();

      BatchResult second = workerB.deliverBatch(50);
      assertThat(second.claimed()).isZero();
      assertThat(second.sent()).isZero();
      assertThat(second.stopRun()).isTrue();
      assertThat(second.stopReason()).isEqualTo(StopReason.LOCKED);

      allowProceed.countDown();
      BatchResult firstResult = first.get(5, TimeUnit.SECONDS);
      assertThat(firstResult.sent()).isEqualTo(2);
      assertThat(firstResult.failed()).isEqualTo(3);
      assertThat(firstResult.stopReason()).isEqualTo(StopReason.DAILY_LIMIT);
    }

    assertThat(sent.get()).isEqualTo(2);
    assertThat(countWhere("d.status = 'SENT'")).isEqualTo(2);
    assertThat(countWhere("d.last_error_class = 'DAILY_LIMIT' AND d.attempts = 1")).isEqualTo(3);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM notification_job_lease WHERE job_key = ?",
                Integer.class,
                ManageDeliveryHandler.DELIVERY_LEASE_KEY))
        .isZero();
  }

  @Test
  @Tag("AC-S2-F17-005-01")
  void slowRecipientLookupPastLeaseBudgetSendsNothingAndReleasesRows() {
    seedPending(student.accountId(), 3, "SLOW-LOOKUP");
    AtomicInteger sends = new AtomicInteger();
    AccountDirectory slowDirectory =
        ids -> {
          clock.advance(Duration.ofMinutes(6));
          return directory.emailsOf(ids);
        };
    ManageDeliveryHandler handler =
        new ManageDeliveryHandler(
            deliveryWrites,
            slowDirectory,
            accounts,
            texts,
            mail -> sends.incrementAndGet(),
            clock,
            new BusinessCalendar(clock),
            transactions,
            Duration.ofMinutes(5),
            100,
            3,
            Duration.ofMinutes(2),
            Duration.ofMinutes(1));

    BatchResult result = handler.deliverBatch(50);

    assertThat(sends.get()).isZero();
    assertThat(result.sent()).isZero();
    assertThat(result.failed()).isZero();
    assertThat(result.released()).isEqualTo(3);
    assertThat(result.stopRun()).isTrue();
    assertThat(result.stopReason()).isEqualTo(StopReason.DEADLINE);
    assertThat(countWhere("d.status = 'PENDING' AND d.attempts = 0")).isEqualTo(3);
  }

  private ManageDeliveryHandler handler(
      MailPort mail, PlatformTransactionManager txManager, int dailyLimit) {
    return new ManageDeliveryHandler(
        deliveryWrites,
        directory,
        accounts,
        texts,
        mail,
        clock,
        new BusinessCalendar(clock),
        txManager,
        Duration.ofMinutes(5),
        dailyLimit);
  }

  private int countWhere(String deliveryCondition) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM notice_delivery d JOIN notice n ON n.id = d.notice_id"
            + " WHERE n.recipient_account_id = ? AND "
            + deliveryCondition,
        Integer.class,
        student.accountId());
  }

  private void seedSentToday(UUID accountId, int count) {
    Timestamp sentAt = Timestamp.from(DAY.minusSeconds(30));
    for (int i = 0; i < count; i++) {
      UUID noticeId = UUID.randomUUID();
      jdbc.update(
          "INSERT INTO notice (id, recipient_account_id, source, source_event_id, kind, record_type, record_ref, owning_team, outcome_recorded_at, created_at)"
              + " VALUES (?, ?, ?, ?, ?, 'APPLICATION', ?, ?, ?, ?)",
          noticeId,
          accountId,
          NoticeSource.APPLICATION.name(),
          "RES-SENT-" + UUID.randomUUID(),
          NoticeKind.APPLICATION_APPROVED.name(),
          "APP-SENT-" + i,
          OwningTeam.ACCOMMODATION.name(),
          sentAt,
          sentAt);
      jdbc.update(
          "INSERT INTO notice_delivery (id, notice_id, channel, status, attempts, sent_at, updated_at, version)"
              + " VALUES (?, ?, 'EMAIL', 'SENT', 1, ?, ?, 1)",
          UUID.randomUUID(),
          noticeId,
          sentAt,
          sentAt);
    }
  }

  private void seedPending(UUID accountId, int count, String tag) {
    Timestamp due = Timestamp.from(DAY.minusSeconds(10));
    List<Object[]> noticeArgs = new ArrayList<>(count);
    List<Object[]> deliveryArgs = new ArrayList<>(count);
    for (int i = 0; i < count; i++) {
      UUID noticeId = UUID.randomUUID();
      noticeArgs.add(
          new Object[] {
            noticeId,
            accountId,
            NoticeSource.APPLICATION.name(),
            "RES-" + tag + "-" + UUID.randomUUID(),
            NoticeKind.APPLICATION_APPROVED.name(),
            "APPLICATION",
            "APP-" + tag + "-" + i,
            OwningTeam.ACCOMMODATION.name(),
            due,
            due
          });
      deliveryArgs.add(new Object[] {UUID.randomUUID(), noticeId, due, due});
    }
    jdbc.batchUpdate(
        "INSERT INTO notice (id, recipient_account_id, source, source_event_id, kind, record_type, record_ref, owning_team, outcome_recorded_at, created_at)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
        noticeArgs);
    jdbc.batchUpdate(
        "INSERT INTO notice_delivery (id, notice_id, channel, status, attempts, next_attempt_at, updated_at, version)"
            + " VALUES (?, ?, 'EMAIL', 'PENDING', 0, ?, ?, 0)",
        deliveryArgs);
  }

  private static final class CountingTxManager implements PlatformTransactionManager {
    private final PlatformTransactionManager delegate;
    final AtomicInteger count = new AtomicInteger();

    CountingTxManager(PlatformTransactionManager delegate) {
      this.delegate = delegate;
    }

    @Override
    public TransactionStatus getTransaction(TransactionDefinition definition)
        throws TransactionException {
      TransactionStatus status = delegate.getTransaction(definition);
      if (status.isNewTransaction()) {
        count.incrementAndGet();
      }
      return status;
    }

    @Override
    public void commit(TransactionStatus status) throws TransactionException {
      delegate.commit(status);
    }

    @Override
    public void rollback(TransactionStatus status) throws TransactionException {
      delegate.rollback(status);
    }
  }
}
