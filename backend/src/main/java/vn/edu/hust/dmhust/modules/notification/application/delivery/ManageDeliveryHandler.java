package vn.edu.hust.dmhust.modules.notification.application.delivery;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
import vn.edu.hust.dmhust.platform.mail.MailDeliveryException;
import vn.edu.hust.dmhust.platform.mail.MailPort;
import vn.edu.hust.dmhust.platform.mail.OutgoingMail;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * Sends the email deliveries that are due (S2-F17 T118, with the failure path of T125). One run:
 *
 * <ol>
 *   <li>claims due {@code PENDING} rows in a short transaction of its own, with {@code FOR UPDATE
 *       SKIP LOCKED}, and leases them for {@code dms.notification.delivery.lease} (5 minutes,
 *       record 19 Q-2), so a run that crashes after the claim leaves them due again after the
 *       lease;
 *   <li>outside any row lock, reads each recipient's address and status from identity, and sends;
 *   <li>records each result in a short transaction of its own, on the claimed row version only.
 * </ol>
 *
 * <p>An Inactive account, an unknown account or one without an address is {@code SUPPRESSED}, with
 * no attempt and no failure entry (record 19 Q-8; proposal P-02). A failed send is one more
 * attempt, due again after {@link RetrySchedule#after}, or {@code FAILED} after the third (T125).
 *
 * <p><b>Daily limit.</b> At most {@code dms.notification.delivery.daily-limit} deliveries (100,
 * record 19 Q-5) are sent per Vietnam calendar day. A send refused by the limit is a failed attempt
 * of class {@value #DAILY_LIMIT} (record 19 Q-7, option A).
 *
 * <p>The transactions use {@code REQUIRES_NEW}: the delivery job runs this inside the advisory-lock
 * transaction of {@code SingleRunJobs}, and the claim must commit before any email is sent.
 */
@Service
public final class ManageDeliveryHandler {

  /** The failure class of a send refused by the daily sending limit. */
  public static final String DAILY_LIMIT = "DAILY_LIMIT";

  /** The failure class of an unexpected error of the mail port. */
  public static final String UNEXPECTED = "UNEXPECTED";

  private static final Logger LOG = LoggerFactory.getLogger(ManageDeliveryHandler.class);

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
      @Value("${dms.notification.delivery.daily-limit:100}") int dailyLimit) {
    if (lease.isNegative() || lease.isZero()) {
      throw new IllegalArgumentException("dms.notification.delivery.lease must be positive");
    }
    if (dailyLimit < 0) {
      throw new IllegalArgumentException("dms.notification.delivery.daily-limit must be >= 0");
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
  }

  /**
   * Claims and handles up to {@code limit} due deliveries.
   *
   * @return the number of deliveries claimed; {@code limit} means more may be due
   */
  // TRACE: US-S2-F17-003 AC-S2-F17-003-01 US-S2-F17-005 AC-S2-F17-005-01 AC-S2-F17-005-05
  public int deliverDue(int limit) {
    if (limit < 1) {
      throw new IllegalArgumentException("limit must be at least 1");
    }
    Instant claimedAt = clock.instant();
    List<ClaimedDelivery> claimed =
        transaction.execute(status -> deliveries.claimDue(claimedAt, claimedAt.plus(lease), limit));
    if (claimed == null || claimed.isEmpty()) {
      return 0;
    }
    Set<UUID> recipients =
        claimed.stream().map(ClaimedDelivery::recipientAccountId).collect(Collectors.toSet());
    Map<UUID, AccountStatus> statuses = accounts.findAll(recipients);
    Map<UUID, String> addresses = directory.emailsOf(recipients);
    LocalDate day = calendar.dateOf(claimedAt);
    int remaining = dailyLimit - sentOn(day);
    for (ClaimedDelivery delivery : claimed) {
      AccountStatus status = statuses.get(delivery.recipientAccountId());
      String address = addresses.get(delivery.recipientAccountId());
      // A batch that crosses Vietnam midnight takes the new day's allowance (Codex, PR #150).
      LocalDate today = calendar.dateOf(clock.instant());
      if (!today.equals(day)) {
        day = today;
        remaining = dailyLimit - sentOn(day);
      }
      if (status == null || !status.active() || address == null || address.isBlank()) {
        record(delivery, Outcome.SUPPRESSED, null);
      } else if (remaining <= 0) {
        record(delivery, Outcome.FAILED, DAILY_LIMIT);
      } else {
        String failure = send(delivery, address);
        if (failure == null) {
          remaining--;
          record(delivery, Outcome.SENT, null);
        } else {
          record(delivery, Outcome.FAILED, failure);
        }
      }
    }
    return claimed.size();
  }

  private enum Outcome {
    SENT,
    SUPPRESSED,
    FAILED
  }

  /** Sends one email; returns the failure class, or null when the server accepted it. */
  private String send(ClaimedDelivery delivery, String address) {
    EmailText text = texts.render(delivery.kind(), delivery.recordRef(), Optional.empty());
    try {
      mail.send(new OutgoingMail(address, text.subject(), text.body()));
      return null;
    } catch (MailDeliveryException failed) {
      return failed.failure().name();
    } catch (RuntimeException unexpected) {
      // Never log the exception itself: its message may quote the address.
      LOG.warn(
          "Delivery {} failed unexpectedly: {}",
          delivery.deliveryId(),
          unexpected.getClass().getSimpleName());
      return UNEXPECTED;
    }
  }

  // TRACE: US-S2-F17-005 AC-S2-F17-005-01
  private void record(ClaimedDelivery delivery, Outcome outcome, String failure) {
    Instant now = clock.instant();
    Boolean recorded =
        transaction.execute(status ->
            switch (outcome) {
              case SENT -> deliveries.markSent(delivery, now);
              case SUPPRESSED -> deliveries.markSuppressed(delivery, now);
              case FAILED ->
                  deliveries.markFailed(
                      delivery,
                      failure,
                      RetrySchedule.after(delivery.attempts() + 1).map(now::plus),
                      now);
            });
    if (!Boolean.TRUE.equals(recorded)) {
      LOG.warn(
          "Delivery {} was claimed again before its result was recorded", delivery.deliveryId());
    }
  }

  /** Deliveries sent on the Vietnam date {@code today}. */
  private int sentOn(LocalDate today) {
    Instant from = today.atStartOfDay(calendar.zone()).toInstant();
    Instant to = today.plusDays(1).atStartOfDay(calendar.zone()).toInstant();
    Integer sent = transaction.execute(status -> deliveries.sentBetween(from, to));
    return sent == null ? 0 : sent;
  }
}
