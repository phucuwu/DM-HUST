package vn.edu.hust.dmhust.modules.notification.application.reminder;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.edu.hust.dmhust.modules.notification.support.NotificationTestConfig.BALANCES;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;
import vn.edu.hust.dmhust.modules.notification.domain.ReminderOccurrence;
import vn.edu.hust.dmhust.modules.notification.support.NotificationIT;
import vn.edu.hust.dmhust.support.MutableClock;
import vn.edu.hust.dmhust.support.MutableClockConfig;
import vn.edu.hust.dmhust.support.Race;

/**
 * S2-F17 T131, quickstart wave 2 scenario 19: reminders three days before the due date and on the
 * first overdue day, by Vietnam date, only for a positive posted balance, once per occurrence. C's
 * {@code PostedBalanceQuery} is the test double {@code FakePostedBalanceQuery} (T130); its (c) and
 * (d) read as C's adapter does. The dates are a leap-year month end no other test uses.
 */
@Import(MutableClockConfig.class)
class ReminderIT extends NotificationIT {

  /** The Vietnam date of the runs: 2032-02-27, two days before a leap-year month end. */
  private static final LocalDate TODAY = LocalDate.of(2032, 2, 27);

  /** 08:00 Vietnam time on {@link #TODAY}. */
  private static final Instant EIGHT = Instant.parse("2032-02-27T01:00:00Z");

  private static final Instant ISSUED = Instant.parse("2032-01-05T03:00:00Z");

  @Autowired private ManageReminderHandler reminders;
  @Autowired private MutableClock clock;

  @BeforeEach
  void freshBalances() {
    BALANCES.reset();
    clock.set(EIGHT);
  }

  @Test
  @Tag("AC-S2-F17-004-01")
  @Tag("AC-S2-F17-004-02")
  void onlyThreeDaysBeforeAndTheFirstOverdueDayGetAReminder() {
    UUID student = UUID.randomUUID();
    UUID inTwo = invoice(student, "INV-R-P2", TODAY.plusDays(2));
    UUID inThree = invoice(student, "INV-R-P3", TODAY.plusDays(3));
    UUID inFour = invoice(student, "INV-R-P4", TODAY.plusDays(4));
    UUID oneAgo = invoice(student, "INV-R-M1", TODAY.minusDays(1));
    UUID twoAgo = invoice(student, "INV-R-M2", TODAY.minusDays(2));

    assertThat(reminders.remind(TODAY)).isEqualTo(2);

    assertThat(TODAY.plusDays(3)).isEqualTo(LocalDate.of(2032, 3, 1));
    assertThat(notices(inThree, ReminderOccurrence.BEFORE_DUE)).isEqualTo(1);
    assertThat(notices(oneAgo, ReminderOccurrence.FIRST_OVERDUE)).isEqualTo(1);
    for (UUID none : new UUID[] {inTwo, inFour, twoAgo}) {
      assertThat(notices(none, ReminderOccurrence.BEFORE_DUE)).isZero();
      assertThat(notices(none, ReminderOccurrence.FIRST_OVERDUE)).isZero();
    }
    assertThat(notices(inThree, ReminderOccurrence.FIRST_OVERDUE)).isZero();
    assertThat(
            jdbc.queryForMap(
                "SELECT kind, record_type, record_ref, owning_team, source FROM notice"
                    + " WHERE source_event_id = ?",
                inThree + ":BEFORE_DUE"))
        .containsEntry("kind", "REMINDER_BEFORE_DUE")
        .containsEntry("record_type", "INVOICE")
        .containsEntry("record_ref", "INV-R-P3")
        .containsEntry("owning_team", "FINANCE")
        .containsEntry("source", "REMINDER");
    assertThat(deliveries(inThree, ReminderOccurrence.BEFORE_DUE)).isEqualTo(1);
    assertThat(noticesOf(student)).isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F17-004-03")
  void onlyAPositivePostedBalanceGetsAReminderAndAPendingClaimChangesNothing() {
    UUID student = UUID.randomUUID();
    LocalDate due = TODAY.plusDays(3);
    UUID paid = invoice(student, "INV-R-ZERO", due);
    BALANCES.receive(paid, 500_000, ISSUED.plusSeconds(60));
    UUID credit = invoice(student, "INV-R-CREDIT", due);
    BALANCES.receive(credit, 600_000, ISSUED.plusSeconds(60));
    // A Pending payment claim is not posted: C's balance stays positive.
    UUID pendingClaim = invoice(student, "INV-R-PENDING", due);

    reminders.remind(TODAY);

    assertThat(notices(paid, ReminderOccurrence.BEFORE_DUE)).isZero();
    assertThat(notices(credit, ReminderOccurrence.BEFORE_DUE)).isZero();
    assertThat(notices(pendingClaim, ReminderOccurrence.BEFORE_DUE)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F17-004-03")
  void incompleteFactsGetNothingThenOneReminderOnceCompleteTheSameDayAndNoneLater() {
    UUID student = UUID.randomUUID();
    UUID invoice = invoice(student, "INV-R-INCOMPLETE", TODAY.plusDays(3));
    BALANCES.markIncomplete(invoice, SourceProblem.UNAVAILABLE);

    assertThat(reminders.remind(TODAY)).isZero();
    assertThat(notices(invoice, ReminderOccurrence.BEFORE_DUE)).isZero();

    BALANCES.markComplete(invoice);
    clock.set(EIGHT.plusSeconds(3600));
    assertThat(reminders.remind(TODAY)).isEqualTo(1);
    assertThat(notices(invoice, ReminderOccurrence.BEFORE_DUE)).isEqualTo(1);

    clock.set(EIGHT.plusSeconds(86_400));
    reminders.remind(TODAY.plusDays(1));
    assertThat(noticesOf(student)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F17-004-04")
  void repeatedAndConcurrentRunsGiveOneNoticePerOccurrence() {
    UUID student = UUID.randomUUID();
    UUID before = invoice(student, "INV-R-ONCE-B", TODAY.plusDays(3));
    UUID overdue = invoice(student, "INV-R-ONCE-O", TODAY.minusDays(1));

    reminders.remind(TODAY);
    reminders.remind(TODAY);
    Race.run(() -> reminders.remind(TODAY), () -> reminders.remind(TODAY));

    assertThat(notices(before, ReminderOccurrence.BEFORE_DUE)).isEqualTo(1);
    assertThat(notices(overdue, ReminderOccurrence.FIRST_OVERDUE)).isEqualTo(1);
    assertThat(deliveries(before, ReminderOccurrence.BEFORE_DUE)).isEqualTo(1);
    assertThat(deliveries(overdue, ReminderOccurrence.FIRST_OVERDUE)).isEqualTo(1);
    assertThat(noticesOf(student)).isEqualTo(2);
  }

  private UUID invoice(UUID student, String reference, LocalDate due) {
    return BALANCES.issue(reference, student, YearMonth.of(2032, 1), due, 500_000, ISSUED);
  }

  private long notices(UUID invoice, ReminderOccurrence occurrence) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM notice WHERE source = 'REMINDER' AND source_event_id = ?",
        Long.class,
        occurrence.eventId(invoice.toString()));
  }

  private long deliveries(UUID invoice, ReminderOccurrence occurrence) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM notice_delivery d JOIN notice n ON n.id = d.notice_id"
            + " WHERE n.source_event_id = ?",
        Long.class,
        occurrence.eventId(invoice.toString()));
  }
}
