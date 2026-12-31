package vn.edu.hust.dmhust.modules.accommodation.application.clearance;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import vn.edu.hust.dmhust.platform.scheduling.SingleRunJobs;

/** A run works through its backlog until it is empty, its time is up or the application stops. */
class ClearanceJobsTest {

  private final ManageClearanceHandler clearances = mock(ManageClearanceHandler.class);
  private final SingleRunJobs lock = mock(SingleRunJobs.class);

  /** The time of the run, moved by the tests. */
  private final AtomicLong nanos = new AtomicLong(Long.MAX_VALUE - 5);

  private final ClearanceJobs jobs = new ClearanceJobs(clearances, lock, nanos::get);

  @BeforeEach
  void theLockIsFree() {
    when(lock.runOnce(anyString(), any()))
        .thenAnswer(call -> {
          call.<Runnable>getArgument(1).run();
          return true;
        });
  }

  @Test
  @Tag("AC-S2-F14-006-04")
  void aPollGoesOnUntilTheFeedIsEmpty() {
    AtomicInteger left = new AtomicInteger(1_000);
    when(clearances.handleNextChange()).thenAnswer(call -> left.getAndDecrement() > 0);

    jobs.pollFinance();

    verify(clearances, times(1_001)).handleNextChange();
  }

  @Test
  @Tag("AC-S2-F14-006-04")
  void aPollEndsWhenItsTimeIsUp() {
    when(clearances.handleNextChange()).thenAnswer(call -> pass(Duration.ofSeconds(1)));

    jobs.pollFinance();

    verify(clearances, times((int) ClearanceJobs.POLL_TIME.toSeconds())).handleNextChange();
  }

  @Test
  @Tag("AC-S2-F14-006-04")
  void aPollEndsAtAFailureAndWhenAnotherInstancePolls() {
    when(clearances.handleNextChange())
        .thenReturn(true)
        .thenThrow(new IllegalStateException("down"));
    jobs.pollFinance();
    verify(clearances, times(2)).handleNextChange();

    doReturn(false).when(lock).runOnce(anyString(), any());
    jobs.pollFinance();
    verify(clearances, times(2)).handleNextChange();
  }

  @Test
  @Tag("AC-S2-F14-006-03")
  void aSweepEvaluatesEachListedStudentOnceAndPassesAFailure() {
    List<UUID> due = students(300);
    when(clearances.due()).thenReturn(due);
    doThrow(new IllegalStateException("down")).when(clearances).evaluate(due.getFirst());

    jobs.sweepPending();

    verify(clearances, times(1)).due();
    due.forEach(student -> verify(clearances, times(1)).evaluate(student));
  }

  @Test
  @Tag("AC-S2-F14-006-03")
  void aSweepEndsWhenItsTimeIsUp() {
    when(clearances.due()).thenReturn(students(300));
    doAnswer(call -> pass(Duration.ofSeconds(1))).when(clearances).evaluate(any());

    jobs.sweepPending();

    verify(clearances, times((int) ClearanceJobs.SWEEP_TIME.toSeconds())).evaluate(any());
  }

  @Test
  @Tag("AC-S2-F14-006-03")
  void aSweepEndsWhenEveryoneFailsAndWhenAnotherInstanceSweeps() {
    when(clearances.due()).thenReturn(students(300));
    doThrow(new IllegalStateException("down")).when(clearances).evaluate(any());
    jobs.sweepPending();
    verify(clearances, times(ClearanceJobs.SWEEP_FAILURES)).evaluate(any());

    doReturn(false).when(lock).runOnce(anyString(), any());
    jobs.sweepPending();
    verify(lock, times(ClearanceJobs.SWEEP_FAILURES + 1)).runOnce(anyString(), any());
  }

  @Test
  @Tag("AC-S2-F14-006-03")
  @Tag("AC-S2-F14-006-04")
  void aClosingApplicationEndsTheRunAfterTheCurrentTransaction() {
    try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
      TestPropertyValues.of("dms.accommodation.clearance.enabled=true").applyTo(context);
      context.registerBean(ManageClearanceHandler.class, () -> clearances);
      context.registerBean(SingleRunJobs.class, () -> lock);
      context.register(ClearanceJobs.class);
      context.refresh();
      ClearanceJobs running = context.getBean(ClearanceJobs.class);
      when(clearances.due()).thenReturn(students(300));
      when(clearances.handleNextChange())
          .thenReturn(true)
          .thenAnswer(call -> {
            context.close();
            return true;
          });

      running.pollFinance();
      running.sweepPending();
    }

    verify(clearances, times(2)).handleNextChange();
    verify(clearances, never()).evaluate(any());
  }

  private boolean pass(Duration time) {
    nanos.addAndGet(time.toNanos());
    return true;
  }

  private static List<UUID> students(int count) {
    return Stream.generate(UUID::randomUUID).limit(count).toList();
  }
}
