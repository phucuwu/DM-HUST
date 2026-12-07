package vn.edu.hust.dmhust.modules.notification.application.notice;

import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.notification.domain.ReminderOccurrence;
import vn.edu.hust.dmhust.platform.scheduling.SingleRunJobs;

/**
 * Deletes notices older than 12 months every day at 03:00 Vietnam time, one instance at a time
 * (AC-S2-F17-009-01). Disabled with {@code dms.notification.polling.enabled=false}.
 */
@Component
@ConditionalOnProperty(
    name = "dms.notification.polling.enabled",
    havingValue = "true",
    matchIfMissing = true)
public class NoticeCleanupJobs {

  private final ManageNoticeHandler notices;
  private final SingleRunJobs jobs;
  private final Clock clock;

  public NoticeCleanupJobs(ManageNoticeHandler notices, SingleRunJobs jobs, Clock clock) {
    this.notices = notices;
    this.jobs = jobs;
    this.clock = clock;
  }

  @Scheduled(cron = "0 0 3 * * *", zone = "Asia/Ho_Chi_Minh")
  public void cleanup() {
    jobs.runOnce(
        "notification.cleanup",
        () -> notices.cleanup(ReminderOccurrence.vietnamDate(clock.instant())));
  }
}
