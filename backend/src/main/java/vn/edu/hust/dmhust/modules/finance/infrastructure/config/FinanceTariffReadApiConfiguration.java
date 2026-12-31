package vn.edu.hust.dmhust.modules.finance.infrastructure.config;

import java.time.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.application.tariff.ManageTariffHandler;
import vn.edu.hust.dmhust.modules.finance.application.tariff.ManageTariffResourceHandler;
import vn.edu.hust.dmhust.modules.finance.application.tariff.ReadTariffDirectoryHandler;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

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

  @Bean
  ManageTariffResourceHandler manageTariffResourceHandler(
      PlatformTransactionManager manager,
      Clock clock,
      FinanceActorGuard actors,
      RequestWriteRepository requests,
      MeterAssignmentReadRepository assignments,
      MeterWriteRepository meters,
      TariffReadRepository tariffs,
      TariffProtectedBasisRepository protectedBasis,
      TariffWriteRepository writes,
      SourceCorrectionWriteRepository origins,
      ObjectMapper json,
      AuditRecorder audit) {
    return new ManageTariffResourceHandler(
        manager,
        actors,
        new ManageTariffHandler(
            manager,
            clock,
            BusinessCalendar.defaultZone(),
            requests,
            assignments,
            meters,
            tariffs,
            protectedBasis,
            writes,
            origins,
            json,
            audit::record));
  }
}
