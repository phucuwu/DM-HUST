package vn.edu.hust.dmhust.modules.notification.application.notice;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.contract.FinancialOutcomeFeed;
import vn.edu.hust.dmhust.modules.identity.contract.AccountStatusQuery;
import vn.edu.hust.dmhust.modules.notification.application.port.read.NoticeReadRepository;
import vn.edu.hust.dmhust.modules.notification.contract.AccommodationOutcomeFeed;
import vn.edu.hust.dmhust.modules.notification.contract.ApplicationOutcomeFeed;
import vn.edu.hust.dmhust.modules.notification.contract.OutcomeEvent;
import vn.edu.hust.dmhust.modules.notification.contract.OutcomePage;
import vn.edu.hust.dmhust.modules.notification.domain.Notice;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeKind;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.modules.notification.domain.OwningTeam;
import vn.edu.hust.dmhust.modules.notification.domain.ReminderOccurrence;
import vn.edu.hust.dmhust.modules.notification.domain.repository.write.NoticeWriteRepository;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * Creates notices from the producers' feeds (US-S2-F17-001) and records the student's reads
 * (US-S2-F17-002). A poll locks only 2.08 rows and never a lock of another module (constitution
 * 2.4.0 §V); the producer read is a snapshot read.
 */
@Service
public class ManageNoticeHandler {

  /** The largest batch one poll transaction reads. */
  public static final int BATCH = 200;

  private static final Logger LOG = LoggerFactory.getLogger(ManageNoticeHandler.class);

  private final NoticeWriteRepository notices;
  private final NoticeReadRepository reads;
  private final ObjectProvider<ApplicationOutcomeFeed> applicationFeed;
  private final ObjectProvider<AccommodationOutcomeFeed> accommodationFeed;
  private final ObjectProvider<FinancialOutcomeFeed> financialFeed;
  private final AccountStatusQuery accounts;
  private final StudentCaller caller;
  private final Clock clock;
  private final TransactionTemplate transaction;

  public ManageNoticeHandler(
      NoticeWriteRepository notices,
      NoticeReadRepository reads,
      ObjectProvider<ApplicationOutcomeFeed> applicationFeed,
      ObjectProvider<AccommodationOutcomeFeed> accommodationFeed,
      ObjectProvider<FinancialOutcomeFeed> financialFeed,
      AccountStatusQuery accounts,
      StudentCaller caller,
      Clock clock,
      PlatformTransactionManager transactions) {
    this.notices = notices;
    this.reads = reads;
    this.applicationFeed = applicationFeed;
    this.accommodationFeed = accommodationFeed;
    this.financialFeed = financialFeed;
    this.accounts = accounts;
    this.caller = caller;
    this.clock = clock;
    this.transaction = new TransactionTemplate(transactions);
  }

  /**
   * Reads one batch of {@code source}'s outcomes after the stored position, inserts their notices
   * with the email delivery of each new one (S2-F17 T112), and advances the position, in one
   * transaction.
   *
   * <p>A page may end with outcomes the producer does not send (its highest position is above its
   * last event's); the position still moves past them, so such outcomes never stall the feed.
   *
   * @return the number of outcomes the producer read for this batch, sent or not; {@code limit}
   *     means more may be waiting
   */
  // TRACE: US-S2-F17-001 AC-S2-F17-001-01 AC-S2-F17-001-02 AC-S2-F17-001-06
  // TRACE: US-S2-F17-001 AC-S2-F17-001-03 AC-S2-F17-001-04
  // TRACE: US-S2-F17-003 AC-S2-F17-003-01 AC-S2-F17-003-02
  public int poll(NoticeSource source, int limit) {
    Integer read =
        transaction.execute(status -> {
          Instant now = clock.instant();
          long position = notices.lockPosition(source, now);
          Optional<OutcomePage> page = read(source, position, limit);
          if (page.isEmpty() || page.get().highestPosition() <= position) {
            return 0;
          }
          List<Notice> batch = new ArrayList<>();
          for (OutcomeEvent event : page.get().events()) {
            toNotice(source, event, now).ifPresent(batch::add);
          }
          List<UUID> created = notices.createIfAbsent(batch);
          notices.createDeliveries(created, now);
          notices.advancePosition(source, page.get().highestPosition(), now);
          return read(page.get(), position, limit);
        });
    return read == null ? 0 : read;
  }

  /** Marks the caller's notice Read; anyone else's is answered as missing (AC-S2-F17-002-03). */
  // TRACE: US-S2-F17-002 AC-S2-F17-002-02 AC-S2-F17-002-03
  public void markRead(UUID noticeId) {
    UUID me = caller.require();
    Boolean mine = transaction.execute(status -> notices.markRead(noticeId, me, clock.instant()));
    if (!Boolean.TRUE.equals(mine)) {
      throw DomainException.notFound();
    }
  }

  /**
   * Marks the caller's notice Read and returns its link target, after checking again that the
   * account is Active. The record itself is read through its owner's endpoint, which rechecks
   * access (research R-04).
   */
  // TRACE: US-S2-F17-002 AC-S2-F17-002-04
  public NoticeTarget open(UUID noticeId) {
    UUID me = caller.require();
    boolean active = accounts.find(me).map(AccountStatusQuery.AccountStatus::active).orElse(false);
    if (!active) {
      throw DomainException.notFound();
    }
    return transaction.execute(status -> {
      var notice = reads.find(noticeId, me).orElseThrow(DomainException::notFound);
      notices.markRead(noticeId, me, clock.instant());
      return new NoticeTarget(notice.recordType(), notice.recordRef());
    });
  }

  /**
   * How many outcomes the producer read: its events, or the span of positions it covered when that
   * is larger (outcomes it does not send), at most {@code limit}.
   */
  private static int read(OutcomePage page, long position, int limit) {
    long covered = Math.min(limit, page.highestPosition() - position);
    return (int) Math.max(page.events().size(), covered);
  }

  private Optional<OutcomePage> read(NoticeSource source, long position, int limit) {
    return switch (source) {
      case APPLICATION ->
          Optional.ofNullable(applicationFeed.getIfAvailable())
              .map(feed -> feed.readAfter(position, limit));
      case RESIDENCY ->
          Optional.ofNullable(accommodationFeed.getIfAvailable())
              .map(feed -> feed.readAfter(position, limit));
      case FINANCE ->
          Optional.ofNullable(financialFeed.getIfAvailable())
              .map(feed -> fromFinance(feed.readAfter(position, limit)));
      case REMINDER -> Optional.empty();
    };
  }

  /**
   * Deletes every notice created before the start of the Vietnam day 12 calendar months before
   * {@code vietnamToday}, with its delivery rows, in transactions of at most {@code batch} notices
   * until none is left. Nothing outside the notice tables is touched.
   *
   * @return the number of notices deleted
   */
  // TRACE: US-S2-F17-009 AC-S2-F17-009-01 AC-S2-F17-009-02
  public int cleanup(LocalDate vietnamToday, int batch) {
    int total = 0;
    while (true) {
      Integer deleted = transaction.execute(status -> cleanupBatch(vietnamToday, batch));
      int n = deleted == null ? 0 : deleted;
      total += n;
      if (n < batch) {
        return total;
      }
    }
  }

  /**
   * Deletes at most {@code batch} of the oldest notices due for cleanup on {@code vietnamToday},
   * joining the caller's transaction.
   *
   * @return the number deleted; fewer than {@code batch} means none is left
   */
  // TRACE: US-S2-F17-009 AC-S2-F17-009-01
  public int cleanupBatch(LocalDate vietnamToday, int batch) {
    if (batch < 1) {
      throw new IllegalArgumentException("batch must be positive");
    }
    Instant cutoff =
        vietnamToday.minusMonths(12).atStartOfDay(ReminderOccurrence.VIETNAM).toInstant();
    return notices.purgeCreatedBefore(cutoff, batch);
  }

  /**
   * C's page in 2.08's terms (S2-F17 T024). The two event records carry the same fields; C's {@code
   * eventId} is its outcome UUID as text.
   */
  // TRACE: US-S2-F17-001 AC-S2-F17-001-01
  private static OutcomePage fromFinance(
      vn.edu.hust.dmhust.modules.finance.contract.OutcomePage page) {
    List<OutcomeEvent> events =
        page.events().stream()
            .map(event ->
                new OutcomeEvent(
                    event.position(),
                    event.eventId(),
                    event.kind(),
                    event.studentAccountId(),
                    event.recordType(),
                    event.recordRef(),
                    event.recordedAt(),
                    event.correctsEventId()))
            .toList();
    return new OutcomePage(events, page.highestPosition());
  }

  private static Optional<Notice> toNotice(NoticeSource source, OutcomeEvent event, Instant now) {
    Optional<NoticeKind> kind = NoticeKind.of(source, event.kind());
    if (kind.isEmpty()) {
      LOG.warn("Skipped an outcome of unknown kind from {}: event {}", source, event.eventId());
      return Optional.empty();
    }
    return Optional.of(
        new Notice(
            UUID.randomUUID(),
            event.studentAccountId(),
            source,
            event.eventId(),
            kind.get(),
            event.recordType(),
            event.recordRef(),
            event.correctsEventId(),
            OwningTeam.of(source),
            event.recordedAt(),
            now,
            Optional.empty()));
  }
}
