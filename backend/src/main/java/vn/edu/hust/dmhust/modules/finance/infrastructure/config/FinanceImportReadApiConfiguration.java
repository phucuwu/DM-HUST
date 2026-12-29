package vn.edu.hust.dmhust.modules.finance.infrastructure.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.metering.ReadMeteringHandler;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "dms.finance.import-read-api.enabled", havingValue = "true")
public class FinanceImportReadApiConfiguration {
  @Bean
  ReadMeteringHandler financeImportReads(
      FinanceActorGuard actors, ImportReadRepository imports, ReadingReadRepository readings) {
    return new ReadMeteringHandler(actors, imports, readings);
  }
}
