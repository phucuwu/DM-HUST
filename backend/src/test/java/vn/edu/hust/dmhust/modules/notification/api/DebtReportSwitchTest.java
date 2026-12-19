package vn.edu.hust.dmhust.modules.notification.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * The debt report stays off until C's finance tables are in the master changelog: without the
 * switch there is no controller, so the endpoints answer as unknown paths instead of failing.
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
