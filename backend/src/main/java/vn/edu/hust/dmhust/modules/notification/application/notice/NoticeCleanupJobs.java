package vn.edu.hust.dmhust.modules.notification.application.notice;

import java.time.Clock;
import java.time.LocalDate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.notification.domain.ReminderOccurrence;
import vn.edu.hust.dmhust.platform.scheduling.SingleRunJobs;

/**
 * Deletes notices older than 12 months daily at 12:00 Vietnam time, in batches of 300, one instance
 * at a time (record 19 Q-3). Each batch is its own transaction under the job's advisory lock. A
 * batch below one is rejected by {@link ManageNoticeHandler#cleanupBatch}. Disabled with {@code
 * dms.notification.polling.enabled=false}.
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
  private final int batch;

  public NoticeCleanupJobs(
      ManageNoticeHandler notices,
      SingleRunJobs jobs,
      Clock clock,
      @Value("${dms.notification.cleanup.batch:300}") int batch) {
    this.notices = notices;
    this.jobs = jobs;
    this.clock = clock;
    this.batch = batch;
  }

  // TRACE: US-S2-F17-009 AC-S2-F17-009-01
  @Scheduled(cron = "${dms.notification.cleanup.cron:0 0 12 * * *}", zone = "Asia/Ho_Chi_Minh")
  public void cleanup() {
    LocalDate today = ReminderOccurrence.vietnamDate(clock.instant());
    int[] deleted = {batch};
    while (deleted[0] == batch) {
      deleted[0] = 0;
      if (!jobs.runOnce(
          "notification.cleanup", () -> deleted[0] = notices.cleanupBatch(today, batch))) {
        return;
      }
    }
  }
}
