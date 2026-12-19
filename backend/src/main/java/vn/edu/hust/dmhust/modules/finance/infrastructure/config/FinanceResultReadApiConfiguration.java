package vn.edu.hust.dmhust.modules.finance.infrastructure.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadMonthResultHandler;
import vn.edu.hust.dmhust.modules.finance.application.port.read.MonthResultReadRepository;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "dms.finance.result-read-api.enabled", havingValue = "true")
public class FinanceResultReadApiConfiguration {
  @Bean
  ReadMonthResultHandler financeMonthResultReads(
      FinanceActorGuard actors, MonthResultReadRepository results, ObjectMapper json) {
    return new ReadMonthResultHandler(actors, results, json);
  }
}
