package vn.edu.hust.dmhust.modules.notification.application.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.notification.application.delivery.ManageDeliveryHandler.BatchResult;
import vn.edu.hust.dmhust.modules.notification.application.delivery.ManageDeliveryHandler.StopReason;

/** Verifies {@link DeliveryJobs} stops cleanly on handler signals and run budgets. */
class DeliveryJobsTest {

  private final ManageDeliveryHandler handler = mock(ManageDeliveryHandler.class);

  @Test
  void stopsImmediatelyWhenBatchSignalsStopRun() {
    when(handler.deliverBatch(DeliveryJobs.BATCH))
        .thenReturn(new BatchResult(50, 0, 0, 50, 0, true, StopReason.DAILY_LIMIT));

    new DeliveryJobs(handler).deliver();

    verify(handler, times(1)).deliverBatch(DeliveryJobs.BATCH);
  }

  @Test
  void respectsMaxBatchesPerRunWhenQueueRemainsFull() {
    when(handler.deliverBatch(DeliveryJobs.BATCH))
        .thenReturn(new BatchResult(50, 50, 0, 0, 0, false, StopReason.NONE));

    new DeliveryJobs(handler, 3, Duration.ofMinutes(2)).deliver();

    verify(handler, times(3)).deliverBatch(DeliveryJobs.BATCH);
  }

  @Test
  void stopsWhenRunDurationBudgetExpires() {
    when(handler.deliverBatch(DeliveryJobs.BATCH))
        .thenAnswer(ignored -> {
          Thread.sleep(25);
          return new BatchResult(50, 50, 0, 0, 0, false, StopReason.NONE);
        });

    new DeliveryJobs(handler, 10, Duration.ofMillis(10)).deliver();

    verify(handler, times(1)).deliverBatch(DeliveryJobs.BATCH);
  }

  @Test
  void validatesBudgetConfiguration() {
    assertThatThrownBy(() -> new DeliveryJobs(handler, 0, Duration.ofMinutes(1)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new DeliveryJobs(handler, 1, Duration.ZERO))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(DeliveryJobs.BATCH).isEqualTo(50);
  }
}
