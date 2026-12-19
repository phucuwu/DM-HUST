package vn.edu.hust.dmhust.modules.finance.infrastructure.config;

import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.billing.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "dms.finance.reference-api.enabled", havingValue = "true")
public class FinanceReferenceApiConfiguration {
  @Bean
  ManageFinancialReferenceHandler manageFinancialReferences(
      PlatformTransactionManager manager,
      FinanceActorGuard actors,
      Clock clock,
      RequestWriteRepository requests,
      FinancialReferenceWriteRepository writes,
      FinancialReferenceReadRepository references,
      PostedBalanceReadRepository balances,
      ObjectMapper json) {
    return new ManageFinancialReferenceHandler(
        manager, actors, clock, requests, writes, references, balances, json);
  }

  @Bean
  ReadFinancialReferenceHandler readFinancialReferences(
      FinanceActorGuard actors, FinancialReferenceReadRepository references) {
    return new ReadFinancialReferenceHandler(actors, references);
  }
}
