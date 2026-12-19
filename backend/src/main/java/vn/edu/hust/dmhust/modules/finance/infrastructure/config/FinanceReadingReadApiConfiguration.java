package vn.edu.hust.dmhust.modules.finance.infrastructure.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.metering.ReadReadingDirectoryHandler;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ReadingDirectoryReadRepository;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "dms.finance.reading-read-api.enabled", havingValue = "true")
public class FinanceReadingReadApiConfiguration {
  @Bean
  ReadReadingDirectoryHandler readReadingDirectoryHandler(
      FinanceActorGuard actors, ReadingDirectoryReadRepository readings) {
    return new ReadReadingDirectoryHandler(actors, readings);
  }
}
