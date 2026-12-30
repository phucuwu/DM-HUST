package vn.edu.hust.dmhust.modules.notification.application.delivery;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.contract.AccountDirectory;
import vn.edu.hust.dmhust.modules.identity.contract.AccountStatusQuery;
import vn.edu.hust.dmhust.modules.identity.contract.AccountStatusQuery.AccountStatus;
import vn.edu.hust.dmhust.modules.notification.application.delivery.port.EmailText;
import vn.edu.hust.dmhust.modules.notification.application.delivery.port.NoticeEmailText;
import vn.edu.hust.dmhust.modules.notification.domain.ClaimedDelivery;
import vn.edu.hust.dmhust.modules.notification.domain.RetrySchedule;
import vn.edu.hust.dmhust.modules.notification.domain.repository.write.DeliveryWriteRepository;
import vn.edu.hust.dmhust.modules.notification.domain.repository.write.DeliveryWriteRepository.OutcomeUpdate;
import vn.edu.hust.dmhust.platform.mail.MailDeliveryException;
import vn.edu.hust.dmhust.platform.mail.MailDeliveryException.Failure;
import vn.edu.hust.dmhust.platform.mail.MailPort;
import vn.edu.hust.dmhust.platform.mail.OutgoingMail;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * Sends the email deliveries that are due (S2-F17 T118, with the failure path of T125). One batch:
 *
 * <ol>
 *   <li>in one short transaction, acquires a short-lived database lease for {@value
 *       #DELIVERY_LEASE_KEY} (so concurrent instances cannot overspend the global daily quota),
 *       claims due {@code PENDING} rows with {@code FOR UPDATE SKIP LOCKED}, leases them for {@code
 *       dms.notification.delivery.lease} (5 minutes, record 19 Q-2), and counts deliveries already
 *       sent today;
 *   <li>outside any database transaction or row lock, reads recipient addresses and statuses from
 *       identity and sends through one reusable {@link MailPort.Batch} session;
 *   <li>in one short transaction (in {@code finally}), records every outcome in batched JDBC
 *       updates guarded by each row's claimed version and releases the delivery lease.
 * </ol>
 *
 * <p>An Inactive account, an unknown account or one without an address is {@code SUPPRESSED}, with
 * no attempt and no failure entry (record 19 Q-8; proposal P-02). A failed send is one more
 * attempt, due again after {@link RetrySchedule#after}, or {@code FAILED} after the third (T125).
 *
 * <p><b>Daily limit.</b> At most {@code dms.notification.delivery.daily-limit} deliveries (100,
 * record 19 Q-5) are sent per Vietnam calendar day. A send refused by the limit is a failed attempt
 * of class {@value #DAILY_LIMIT} (record 19 Q-7, option A). Once exhausted in a batch, {@link
 * BatchResult#stopRun()} is true so {@link DeliveryJobs} stops instead of draining the remaining
 * backlog in a tight loop.
 *
 * <p><b>Circuit breaker and lease safety.</b> {@code NOT_CONFIGURED} and {@code AUTH} stop the
 * batch after the first failure; consecutive {@code CONNECT} or {@code TIMEOUT} failures stop it at
 * {@code dms.notification.delivery.circuit-breaker-threshold} (default 3); and a monotonic deadline
 * capped at {@code min(max-batch-duration, lease / 2)} stops sending before the lease expires.
 * Unsent rows after a stop are released back to {@code PENDING} without incrementing {@code
 * attempts}, with {@code next_attempt_at = min(now + release-backoff, leaseUntil)}.
 *
 * <p>Transactions use {@code REQUIRES_NEW} so direct callers running inside an outer transaction
 * still commit the claim before any email is sent.
 */
@Service
public final class ManageDeliveryHandler {

  /** The failure class of a send refused by the daily sending limit. */
  public static final String DAILY_LIMIT = "DAILY_LIMIT";

  /** The failure class of an unexpected error of the mail port. */
  public static final String UNEXPECTED = "UNEXPECTED";

  /** Database lease key serializing delivery batches across instances. */
  public static final String DELIVERY_LEASE_KEY = "notification.deliver";

  /**
   * No send starts in the second half of the lease, so half of it must cover the slowest single
   * send: SMTP bounds each network operation to ten seconds, not the whole send. A shorter lease
   * could expire mid-send and let another worker send the same email.
   */
  static final Duration MIN_LEASE = Duration.ofMinutes(5);

  /** Why a delivery batch told the scheduler to stop draining further batches in this tick. */
  public enum StopReason {
    NONE,
    EMPTY,
    LOCKED,
    PARTIAL,
    DAILY_LIMIT,
    CIRCUIT_OPEN,
    DEADLINE,
    NOT_CONFIGURED,
    AUTH
  }

  /** Summary of one {@link #deliverBatch(int)} call. */
  public record BatchResult(
      int claimed,
      int sent,
      int suppressed,
      int failed,
      int released,
      boolean stopRun,
      StopReason stopReason) {}

  private static final Logger LOG = LoggerFactory.getLogger(ManageDeliveryHandler.class);
  private static final int DEFAULT_CIRCUIT_BREAKER_THRESHOLD = 3;
  private static final Duration DEFAULT_MAX_BATCH_DURATION = Duration.ofMinutes(2);
  private static final Duration DEFAULT_RELEASE_BACKOFF = Duration.ofMinutes(1);

  private final DeliveryWriteRepository deliveries;
  private final AccountDirectory directory;
  private final AccountStatusQuery accounts;
  private final NoticeEmailText texts;
  private final MailPort mail;
  private final Clock clock;
  private final BusinessCalendar calendar;
  private final TransactionTemplate transaction;
  private final Duration lease;
  private final int dailyLimit;
  private final int circuitBreakerThreshold;
  private final Duration maxBatchDuration;
  private final Duration releaseBackoff;

  public ManageDeliveryHandler(
      DeliveryWriteRepository deliveries,
      AccountDirectory directory,
      AccountStatusQuery accounts,
      NoticeEmailText texts,
      MailPort mail,
      Clock clock,
      BusinessCalendar calendar,
      PlatformTransactionManager transactions,
      Duration lease,
      int dailyLimit) {
    this(
        deliveries,
        directory,
        accounts,
        texts,
        mail,
        clock,
        calendar,
        transactions,
        lease,
        dailyLimit,
        DEFAULT_CIRCUIT_BREAKER_THRESHOLD,
        DEFAULT_MAX_BATCH_DURATION,
        DEFAULT_RELEASE_BACKOFF);
  }

  @Autowired
  public ManageDeliveryHandler(
      DeliveryWriteRepository deliveries,
      AccountDirectory directory,
      AccountStatusQuery accounts,
      NoticeEmailText texts,
      MailPort mail,
      Clock clock,
      BusinessCalendar calendar,
      PlatformTransactionManager transactions,
      @Value("${dms.notification.delivery.lease:PT5M}") Duration lease,
      @Value("${dms.notification.delivery.daily-limit:100}") int dailyLimit,
      @Value("${dms.notification.delivery.circuit-breaker-threshold:3}")
          int circuitBreakerThreshold,
      @Value("${dms.notification.delivery.max-batch-duration:PT2M}") Duration maxBatchDuration,
      @Value("${dms.notification.delivery.release-backoff:PT1M}") Duration releaseBackoff) {
    if (lease.compareTo(MIN_LEASE) < 0) {
      throw new IllegalArgumentException(
          "dms.notification.delivery.lease must be at least " + MIN_LEASE);
    }
    if (dailyLimit < 0) {
      throw new IllegalArgumentException("dms.notification.delivery.daily-limit must be >= 0");
    }
    if (circuitBreakerThreshold < 1) {
      throw new IllegalArgumentException(
          "dms.notification.delivery.circuit-breaker-threshold must be at least 1");
    }
    if (maxBatchDuration.isNegative() || maxBatchDuration.isZero()) {
      throw new IllegalArgumentException(
          "dms.notification.delivery.max-batch-duration must be positive");
    }
    if (releaseBackoff.isNegative()) {
      throw new IllegalArgumentException("dms.notification.delivery.release-backoff must be >= 0");
    }
    this.deliveries = deliveries;
    this.directory = directory;
    this.accounts = accounts;
    this.texts = texts;
    this.mail = mail;
    this.clock = clock;
    this.calendar = calendar;
    this.transaction = new TransactionTemplate(transactions);
    this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    this.lease = lease;
    this.dailyLimit = dailyLimit;
    this.circuitBreakerThreshold = circuitBreakerThreshold;
    Duration halfLease = lease.dividedBy(2);
    this.maxBatchDuration =
        maxBatchDuration.compareTo(halfLease) <= 0 ? maxBatchDuration : halfLease;
    this.releaseBackoff = releaseBackoff;
  }

  /**
   * Claims and handles up to {@code limit} due deliveries.
   *
   * @return the number of deliveries claimed; {@code limit} means more may be due
   */
  // TRACE: US-S2-F17-003 AC-S2-F17-003-01 US-S2-F17-005 AC-S2-F17-005-01 AC-S2-F17-005-05
  public int deliverDue(int limit) {
    return deliverBatch(limit).claimed();
  }

  /**
   * Claims and handles up to {@code limit} due deliveries, returning counts and whether the
   * scheduler should stop draining further batches in this tick.
   */
  // TRACE: US-S2-F17-003 AC-S2-F17-003-01 US-S2-F17-005 AC-S2-F17-005-01 AC-S2-F17-005-05
  public BatchResult deliverBatch(int limit) {
    if (limit < 1) {
      throw new IllegalArgumentException("limit must be at least 1");
    }
    // Start the monotonic budget before claiming so lookup latency counts against the lease.
    long deadlineNanos = System.nanoTime() + maxBatchDuration.toNanos();
    Instant claimedAt = clock.instant();
    Instant leaseUntil = claimedAt.plus(lease);
    LocalDate initialDay = calendar.dateOf(claimedAt);
    UUID leaseToken = UUID.randomUUID();
    ClaimSnapshot snapshot =
        transaction.execute(status -> {
          if (!deliveries.acquireJobLease(DELIVERY_LEASE_KEY, leaseToken, claimedAt, leaseUntil)) {
            return ClaimSnapshot.LOCKED;
          }
          List<ClaimedDelivery> rows = deliveries.claimDue(claimedAt, leaseUntil, limit);
          if (rows == null || rows.isEmpty()) {
            deliveries.releaseJobLease(DELIVERY_LEASE_KEY, leaseToken);
            return ClaimSnapshot.EMPTY;
          }
          return new ClaimSnapshot(rows, sentBetweenCount(initialDay), false);
        });
    if (snapshot == null || snapshot.locked()) {
      return new BatchResult(0, 0, 0, 0, 0, true, StopReason.LOCKED);
    }
    if (snapshot.claimed().isEmpty()) {
      return new BatchResult(0, 0, 0, 0, 0, true, StopReason.EMPTY);
    }

    List<ClaimedDelivery> claimed = snapshot.claimed();
    List<OutcomeUpdate> outcomes = new ArrayList<>(claimed.size());
    int sent = 0;
    int suppressed = 0;
    int failed = 0;
    int released = 0;
    boolean quotaExhausted = false;
    StopReason stopReason = StopReason.NONE;

    try {
      Set<UUID> recipients =
          claimed.stream().map(ClaimedDelivery::recipientAccountId).collect(Collectors.toSet());
      Map<UUID, AccountStatus> statuses = accounts.findAll(recipients);
      Map<UUID, String> addresses = directory.emailsOf(recipients);

      LocalDate day = initialDay;
      int remaining = dailyLimit - snapshot.sentOnInitialDay();
      int consecutiveNetworkFailures = 0;

      try (MailPort.Batch batch = mail.openBatch()) {
        for (ClaimedDelivery delivery : claimed) {
          AccountStatus status = statuses.get(delivery.recipientAccountId());
          String address = addresses.get(delivery.recipientAccountId());
          // A batch that crosses Vietnam midnight takes the new day's allowance (Codex, PR #150).
          // Include buffered SENT outcomes from this batch that have not yet been flushed.
          LocalDate today = calendar.dateOf(clock.instant());
          if (!today.equals(day)) {
            day = today;
            remaining = dailyLimit - sentOn(day, outcomes);
            quotaExhausted = false;
          }
          if (status == null || !status.active() || address == null || address.isBlank()) {
            outcomes.add(OutcomeUpdate.suppressed(delivery, clock.instant()));
            suppressed++;
          } else if (stopReason != StopReason.NONE) {
            Instant now = clock.instant();
            outcomes.add(OutcomeUpdate.released(delivery, releaseAt(now, leaseUntil), now));
            released++;
          } else if (remaining <= 0) {
            // Record 19 Q-7 option A: a send refused by the daily limit counts as a failed attempt.
            quotaExhausted = true;
            Instant now = clock.instant();
            outcomes.add(
                OutcomeUpdate.failed(
                    delivery,
                    DAILY_LIMIT,
                    RetrySchedule.after(delivery.attempts() + 1).map(now::plus),
                    now));
            failed++;
          } else if (System.nanoTime() >= deadlineNanos || !clock.instant().isBefore(leaseUntil)) {
            stopReason = StopReason.DEADLINE;
            Instant now = clock.instant();
            outcomes.add(OutcomeUpdate.released(delivery, releaseAt(now, leaseUntil), now));
            released++;
          } else {
            SendResult result = send(batch, delivery, address);
            Instant now = clock.instant();
            if (result.succeeded()) {
              remaining--;
              consecutiveNetworkFailures = 0;
              outcomes.add(OutcomeUpdate.sent(delivery, now));
              sent++;
            } else {
              outcomes.add(
                  OutcomeUpdate.failed(
                      delivery,
                      result.errorClass(),
                      RetrySchedule.after(delivery.attempts() + 1).map(now::plus),
                      now));
              failed++;
              Failure failure = result.failure();
              if (failure == Failure.NOT_CONFIGURED) {
                stopReason = StopReason.NOT_CONFIGURED;
              } else if (failure == Failure.AUTH) {
                stopReason = StopReason.AUTH;
              } else if (failure == Failure.CONNECT || failure == Failure.TIMEOUT) {
                consecutiveNetworkFailures++;
                if (consecutiveNetworkFailures >= circuitBreakerThreshold) {
                  stopReason = StopReason.CIRCUIT_OPEN;
                }
              } else {
                consecutiveNetworkFailures = 0;
              }
            }
          }
        }
      }
    } finally {
      record(outcomes, leaseToken);
    }

    boolean stopRun;
    StopReason finalReason;
    if (stopReason != StopReason.NONE) {
      stopRun = true;
      finalReason = stopReason;
    } else if (quotaExhausted) {
      stopRun = true;
      finalReason = StopReason.DAILY_LIMIT;
    } else if (claimed.size() < limit) {
      stopRun = true;
      finalReason = StopReason.PARTIAL;
    } else {
      stopRun = false;
      finalReason = StopReason.NONE;
    }
    return new BatchResult(
        claimed.size(), sent, suppressed, failed, released, stopRun, finalReason);
  }

  private record ClaimSnapshot(
      List<ClaimedDelivery> claimed, int sentOnInitialDay, boolean locked) {
    static final ClaimSnapshot EMPTY = new ClaimSnapshot(List.of(), 0, false);
    static final ClaimSnapshot LOCKED = new ClaimSnapshot(List.of(), 0, true);
  }

  private Instant releaseAt(Instant now, Instant leaseUntil) {
    Instant candidate = now.plus(releaseBackoff);
    return candidate.isBefore(leaseUntil) ? candidate : leaseUntil;
  }

  private record SendResult(Failure failure, String errorClass) {
    static final SendResult OK = new SendResult(null, null);
    static final SendResult UNEXPECTED_RESULT = new SendResult(null, UNEXPECTED);

    boolean succeeded() {
      return errorClass == null;
    }
  }

  /** Sends one email; returns {@link SendResult#OK} when the server accepted it. */
  private SendResult send(MailPort.Batch batch, ClaimedDelivery delivery, String address) {
    EmailText text = texts.render(delivery.kind(), delivery.recordRef(), Optional.empty());
    try {
      batch.send(new OutgoingMail(address, text.subject(), text.body()));
      return SendResult.OK;
    } catch (MailDeliveryException failed) {
      return new SendResult(failed.failure(), failed.failure().name());
    } catch (RuntimeException unexpected) {
      // Never log the exception itself: its message may quote the address.
      LOG.warn(
          "Delivery {} failed unexpectedly: {}",
          delivery.deliveryId(),
          unexpected.getClass().getSimpleName());
      return SendResult.UNEXPECTED_RESULT;
    }
  }

  // TRACE: US-S2-F17-005 AC-S2-F17-005-01
  private void record(List<OutcomeUpdate> outcomes, UUID leaseToken) {
    List<UUID> stale =
        transaction.execute(status -> {
          List<UUID> missed = outcomes.isEmpty() ? List.of() : deliveries.recordOutcomes(outcomes);
          deliveries.releaseJobLease(DELIVERY_LEASE_KEY, leaseToken);
          return missed;
        });
    if (stale != null) {
      for (UUID deliveryId : stale) {
        LOG.warn("Delivery {} was claimed again before its result was recorded", deliveryId);
      }
    }
  }

  /**
   * Deliveries sent on the Vietnam date {@code today}, including buffered outcomes in this batch.
   */
  private int sentOn(LocalDate today, List<OutcomeUpdate> buffered) {
    Integer inDb = transaction.execute(status -> sentBetweenCount(today));
    int count = inDb == null ? 0 : inDb;
    for (OutcomeUpdate update : buffered) {
      if (update.kind() == OutcomeUpdate.Kind.SENT && calendar.dateOf(update.now()).equals(today)) {
        count++;
      }
    }
    return count;
  }

  private int sentBetweenCount(LocalDate today) {
    Instant from = today.atStartOfDay(calendar.zone()).toInstant();
    Instant to = today.plusDays(1).atStartOfDay(calendar.zone()).toInstant();
    return deliveries.sentBetween(from, to);
  }
}
