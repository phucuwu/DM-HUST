package vn.edu.hust.dmhust.modules.notification.application.notice;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.platform.scheduling.SingleRunJobs;

/** S2-F17 T136: the daily run deletes batch after batch, each under the job's lock. */
class NoticeCleanupJobsTest {

  /** 17:30 UTC on 14 March is already 15 March in Vietnam. */
  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2027-03-14T17:30:00Z"), ZoneOffset.UTC);

  private static final LocalDate VIETNAM_TODAY = LocalDate.of(2027, 3, 15);

  private final ManageNoticeHandler notices = mock(ManageNoticeHandler.class);
  private final SingleRunJobs jobs = mock(SingleRunJobs.class);

  @Test
  @Tag("AC-S2-F17-009-01")
  void runsBatchesOnTheVietnamDateUntilOneIsShort() {
    lockAlwaysFree();
    when(notices.cleanupBatch(VIETNAM_TODAY, 300)).thenReturn(300, 300, 12);

    new NoticeCleanupJobs(notices, jobs, CLOCK, 300).cleanup();

    verify(notices, times(3)).cleanupBatch(VIETNAM_TODAY, 300);
    verify(jobs, times(3)).runOnce(anyString(), any());
  }

  @Test
  @Tag("AC-S2-F17-009-01")
  void stopsWhenAnotherInstanceHoldsTheLock() {
    when(jobs.runOnce(anyString(), any())).thenReturn(false);

    new NoticeCleanupJobs(notices, jobs, CLOCK, 300).cleanup();

    verify(notices, never()).cleanupBatch(any(), org.mockito.ArgumentMatchers.anyInt());
  }

  private void lockAlwaysFree() {
    when(jobs.runOnce(anyString(), any()))
        .thenAnswer(call -> {
          call.<Runnable>getArgument(1).run();
          return true;
        });
  }
}
