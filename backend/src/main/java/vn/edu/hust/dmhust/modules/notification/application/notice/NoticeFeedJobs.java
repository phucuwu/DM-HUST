package vn.edu.hust.dmhust.modules.notification.application.notice;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.platform.scheduling.SingleRunJobs;

/**
 * Polls each producer every 30 seconds, one instance at a time, so a notice appears within a minute
 * of its outcome (proposal P-01). Disabled with {@code dms.notification.polling.enabled=false}.
 *
 * <p>C's finance feed is polled only with {@code dms.notification.polling.finance-enabled=true}
 * (default false): C's {@code finance/} changesets are not yet in the production master changelog
 * (S2-F15 T027), so its feed has no table to read in a deployed database. Turn it on when they are.
 */
@Component
@ConditionalOnProperty(
    name = "dms.notification.polling.enabled",
    havingValue = "true",
    matchIfMissing = true)
public class NoticeFeedJobs {

  private final ManageNoticeHandler notices;
  private final SingleRunJobs jobs;
  private final boolean financeEnabled;

  public NoticeFeedJobs(
      ManageNoticeHandler notices,
      SingleRunJobs jobs,
      @Value("${dms.notification.polling.finance-enabled:false}") boolean financeEnabled) {
    this.notices = notices;
    this.jobs = jobs;
    this.financeEnabled = financeEnabled;
  }

  @Scheduled(fixedDelay = 30_000, initialDelay = 30_000)
  public void pollApplications() {
    drain(NoticeSource.APPLICATION);
  }

  @Scheduled(fixedDelay = 30_000, initialDelay = 30_000)
  public void pollResidency() {
    drain(NoticeSource.RESIDENCY);
  }

  // TRACE: US-S2-F17-001 AC-S2-F17-001-01
  @Scheduled(fixedDelay = 30_000, initialDelay = 30_000)
  public void pollFinance() {
    if (financeEnabled) {
      drain(NoticeSource.FINANCE);
    }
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
