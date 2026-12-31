package vn.edu.hust.dmhust.modules.notification.application.notice;

import org.springframework.beans.factory.BeanFactoryUtils;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.notification.contract.AccommodationOutcomeFeed;
import vn.edu.hust.dmhust.modules.notification.contract.ApplicationOutcomeFeed;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.platform.scheduling.SingleRunJobs;

/**
 * Polls each producer every 30 seconds, one instance at a time, so a notice appears within a minute
 * of its outcome (proposal P-01). Disabled with {@code dms.notification.polling.enabled=false}.
 *
 * <p>C's finance feed is polled only with {@code dms.notification.polling.finance-enabled=true}
 * (default false), so a database without C's {@code finance/} tables is never read. {@code
 * application.yml} turns it on now that they are in the master changelog (record 22 C-3).
 */
@Component
@ConditionalOnProperty(
    name = "dms.notification.polling.enabled",
    havingValue = "true",
    matchIfMissing = true)
public class NoticeFeedJobs {

  private final ManageNoticeHandler notices;
  private final SingleRunJobs jobs;
  private final ListableBeanFactory beans;
  private final boolean financeEnabled;

  public NoticeFeedJobs(
      ManageNoticeHandler notices,
      SingleRunJobs jobs,
      ListableBeanFactory beans,
      @Value("${dms.notification.polling.finance-enabled:false}") boolean financeEnabled) {
    this.notices = notices;
    this.jobs = jobs;
    this.beans = beans;
    this.financeEnabled = financeEnabled;
  }

  // TRACE: US-S2-F17-001 AC-S2-F17-001-01
  @Scheduled(fixedDelay = 30_000, initialDelay = 30_000)
  public void pollApplications() {
    if (hasFeed(ApplicationOutcomeFeed.class)) {
      drain(NoticeSource.APPLICATION);
    }
  }

  // TRACE: US-S2-F17-001 AC-S2-F17-001-01
  @Scheduled(fixedDelay = 30_000, initialDelay = 30_000)
  public void pollResidency() {
    if (hasFeed(AccommodationOutcomeFeed.class)) {
      drain(NoticeSource.RESIDENCY);
    }
  }

  // TRACE: US-S2-F17-001 AC-S2-F17-001-01
  @Scheduled(fixedDelay = 30_000, initialDelay = 30_000)
  public void pollFinance() {
    if (financeEnabled) {
      drain(NoticeSource.FINANCE);
    }
  }

  // Leave provider selection to the locked poll. The first poll creates the cursor at zero.
  private boolean hasFeed(Class<?> type) {
    return BeanFactoryUtils.beanNamesForTypeIncludingAncestors(beans, type).length > 0;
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
