package vn.edu.hust.dmhust.modules.notification.application.notice;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.platform.scheduling.SingleRunJobs;

/**
 * Polls each producer every 30 seconds, one instance at a time, so a notice appears within a minute
 * of its outcome (proposal P-01). Disabled with {@code dms.notification.polling.enabled=false}.
 */
@Component
@ConditionalOnProperty(
    name = "dms.notification.polling.enabled",
    havingValue = "true",
    matchIfMissing = true)
public class NoticeFeedJobs {

  private final ManageNoticeHandler notices;
  private final SingleRunJobs jobs;

  public NoticeFeedJobs(ManageNoticeHandler notices, SingleRunJobs jobs) {
    this.notices = notices;
    this.jobs = jobs;
  }

  @Scheduled(fixedDelay = 30_000, initialDelay = 30_000)
  public void pollApplications() {
    drain(NoticeSource.APPLICATION);
  }

  @Scheduled(fixedDelay = 30_000, initialDelay = 30_000)
  public void pollResidency() {
    drain(NoticeSource.RESIDENCY);
  }

  private void drain(NoticeSource source) {
    String key = "notification.poll." + source.name();
    int[] read = {ManageNoticeHandler.BATCH};
    while (read[0] == ManageNoticeHandler.BATCH) {
      read[0] = 0;
      if (!jobs.runOnce(key, () -> read[0] = notices.poll(source, ManageNoticeHandler.BATCH))) {
        return;
      }
    }
  }
}
