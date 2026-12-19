package vn.edu.hust.dmhust.modules.finance.infrastructure.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.application.tariff.ReadTariffDirectoryHandler;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "dms.finance.tariff-read-api.enabled", havingValue = "true")
public class FinanceTariffReadApiConfiguration {
  @Bean
  ReadTariffDirectoryHandler readTariffDirectoryHandler(
      FinanceActorGuard actors,
      TariffReadRepository tariffs,
      TariffHistoryReadRepository histories) {
    return new ReadTariffDirectoryHandler(actors, tariffs, histories);
  }
}
