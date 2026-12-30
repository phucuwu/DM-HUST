package vn.edu.hust.dmhust.modules.notification.application.reminder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceRow;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceSlice;
import vn.edu.hust.dmhust.modules.finance.contract.InvoiceKey;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.notification.domain.Notice;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.modules.notification.domain.OwningTeam;
import vn.edu.hust.dmhust.modules.notification.domain.ReminderOccurrence;
import vn.edu.hust.dmhust.modules.notification.domain.repository.write.NoticeWriteRepository;

/**
 * Creates payment reminders (US-S2-F17-004): three days before the due date and on the first
 * overdue day, by Vietnam calendar date. C's {@link PostedBalanceQuery} (c) and (d) names the
 * invoices with a positive posted balance due on the date; 2.08 never computes a balance. A row
 * whose facts are incomplete gets nothing on this run; the next hourly run of the same day checks
 * it again (proposal P-03). One notice per invoice and occurrence, however often this runs.
 */
@Service
public class ManageReminderHandler {

  /** Invoices read per page of C's rows-only port (its limit is 15,000). */
  static final int PAGE = 5000;

  private static final String INVOICE = "INVOICE";

  private final PostedBalanceQuery balances;
  private final NoticeWriteRepository notices;
  private final Clock clock;
  private final TransactionTemplate transaction;

  public ManageReminderHandler(
      PostedBalanceQuery balances,
      NoticeWriteRepository notices,
      Clock clock,
      PlatformTransactionManager transactions) {
    this.balances = balances;
    this.notices = notices;
    this.clock = clock;
    this.transaction = new TransactionTemplate(transactions);
  }

  /**
   * Creates the reminders that the Vietnam date {@code vietnamDate} calls for.
   *
   * @return the number of reminder notices created by this call
   */
  // TRACE: US-S2-F17-004 AC-S2-F17-004-01 AC-S2-F17-004-02 AC-S2-F17-004-03 AC-S2-F17-004-04
  public int remind(LocalDate vietnamDate) {
    BalanceReference reference = balances.captureReadReference(clock.instant());
    int created = 0;
    for (ReminderOccurrence occurrence : ReminderOccurrence.values()) {
      Optional<InvoiceKey> after = Optional.empty();
      do {
        BalanceSlice page = read(occurrence, vietnamDate, reference, after);
        created += record(occurrence, page.rows());
        after = page.nextKey();
      } while (after.isPresent());
    }
    return created;
  }

  private BalanceSlice read(
      ReminderOccurrence occurrence,
      LocalDate vietnamDate,
      BalanceReference reference,
      Optional<InvoiceKey> after) {
    return switch (occurrence) {
      case BEFORE_DUE ->
          balances.dueRowsOn(occurrence.dueDateOn(vietnamDate), reference, after, PAGE);
      // C applies the 2.06 due-date boundary to "first overdue day".
      case FIRST_OVERDUE -> balances.firstOverdueRowsOn(vietnamDate, reference, after, PAGE);
    };
  }

  // TRACE: US-S2-F17-004 AC-S2-F17-004-03 AC-S2-F17-004-04
  private int record(ReminderOccurrence occurrence, List<BalanceRow> rows) {
    Instant now = clock.instant();
    List<Notice> batch = new ArrayList<>();
    for (BalanceRow row : rows) {
      if (!row.complete() || row.positiveOutstanding().signum() <= 0) {
        continue;
      }
      batch.add(
          new Notice(
              UUID.randomUUID(),
              row.studentAccountId(),
              NoticeSource.REMINDER,
              occurrence.eventId(row.invoiceId().toString()),
              occurrence.kind(),
              INVOICE,
              row.invoiceReference(),
              Optional.empty(),
              OwningTeam.FINANCE,
              now,
              now,
              Optional.empty()));
    }
    if (batch.isEmpty()) {
      return 0;
    }
    Integer created =
        transaction.execute(status -> {
          List<UUID> ids = notices.createIfAbsent(batch);
          notices.createDeliveries(ids, now);
          return ids.size();
        });
    return created == null ? 0 : created;
  }
}
