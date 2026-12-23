package vn.edu.hust.dmhust.modules.notification.application.reminder;

import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.notification.domain.ReminderOccurrence;
import vn.edu.hust.dmhust.platform.scheduling.SingleRunJobs;

/**
 * Runs the reminders hourly from 08:00 to 23:00 Vietnam time ([DEC19] AR-6), one instance at a
 * time; a later run of the same day picks up facts that were incomplete (P-03). Disabled with
 * {@code dms.notification.polling.enabled=false}.
 *
 * <p>Off unless {@code dms.notification.reminders.enabled=true} (default false): C's {@code
 * finance/} changesets are not yet in the production master changelog (S2-F15 T027), so its posted
 * balances have no table to read in a deployed database, as for the finance feed and the debt
 * report. Turn it on when they are.
 */
@Component
@ConditionalOnProperty(
    name = "dms.notification.polling.enabled",
    havingValue = "true",
    matchIfMissing = true)
public class ReminderJobs {

  private final ManageReminderHandler reminders;
  private final SingleRunJobs jobs;
  private final Clock clock;
  private final boolean enabled;

  public ReminderJobs(
      ManageReminderHandler reminders,
      SingleRunJobs jobs,
      Clock clock,
      @Value("${dms.notification.reminders.enabled:false}") boolean enabled) {
    this.reminders = reminders;
    this.jobs = jobs;
    this.clock = clock;
    this.enabled = enabled;
  }

  // TRACE: US-S2-F17-004 AC-S2-F17-004-01 AC-S2-F17-004-02 AC-S2-F17-004-04
  @Scheduled(cron = "0 0 8-23 * * *", zone = "Asia/Ho_Chi_Minh")
  public void remind() {
    if (!enabled) {
      return;
    }
    jobs.runOnce(
        "notification.remind",
        () -> reminders.remind(ReminderOccurrence.vietnamDate(clock.instant())));
  }
}
