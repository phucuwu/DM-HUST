package vn.edu.hust.dmhust.modules.notification.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * The debt report is off unless its switch is on: without it there is no controller, so the
 * endpoints answer as unknown paths instead of failing. {@code application.yml} turns it on now
 * that C's Finance tables are in the master changelog (record 22 C-3).
 */
class DebtReportSwitchTest {

  private final ApplicationContextRunner context =
      new ApplicationContextRunner().withUserConfiguration(DebtReportController.class);

  @Test
  void theDebtReportIsOffByDefault() {
    context.run(started -> assertThat(started).doesNotHaveBean(DebtReportController.class));
  }

  @Test
  void theDebtReportIsOffWhenTheSwitchIsFalse() {
    context
        .withPropertyValues("dms.notification.debt-report.enabled=false")
        .run(started -> assertThat(started).doesNotHaveBean(DebtReportController.class));
  }
}
