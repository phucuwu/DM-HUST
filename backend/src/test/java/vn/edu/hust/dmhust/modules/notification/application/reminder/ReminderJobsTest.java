package vn.edu.hust.dmhust.modules.notification.application.reminder;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.platform.scheduling.SingleRunJobs;

/** S2-F17 T133: the hourly run uses the Vietnam date, and stays off until switched on. */
class ReminderJobsTest {

  /** 17:30 UTC on 14 March is already 15 March in Vietnam. */
  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2027-03-14T17:30:00Z"), ZoneOffset.UTC);

  private final ManageReminderHandler reminders = mock(ManageReminderHandler.class);
  private final SingleRunJobs jobs = mock(SingleRunJobs.class);

  @Test
  @Tag("AC-S2-F17-004-01")
  void remindsOnTheVietnamDateUnderTheJobLock() {
    when(jobs.runOnce(anyString(), any()))
        .thenAnswer(call -> {
          call.<Runnable>getArgument(1).run();
          return true;
        });

    new ReminderJobs(reminders, jobs, CLOCK, true).remind();

    verify(jobs).runOnce(org.mockito.ArgumentMatchers.eq("notification.remind"), any());
    verify(reminders).remind(LocalDate.of(2027, 3, 15));
  }

  @Test
  void doesNothingUntilSwitchedOn() {
    new ReminderJobs(reminders, jobs, CLOCK, false).remind();

    verify(jobs, never()).runOnce(anyString(), any());
    verify(reminders, never()).remind(any());
  }
}
