package vn.edu.hust.dmhust.modules.finance.infrastructure.config;

import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.meter.ManageMeterCatalogHandler;
import vn.edu.hust.dmhust.modules.finance.application.meter.ManageMeterHandler;
import vn.edu.hust.dmhust.modules.finance.application.meter.ReadMeterAssignmentHandler;
import vn.edu.hust.dmhust.modules.finance.application.meter.ReadMeterDirectoryHandler;
import vn.edu.hust.dmhust.modules.finance.application.port.read.MeterAssignmentReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.MeterReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;

/** Opt-in candidate: production activation requires reviewed HTTP and Finance schema rollout. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "dms.finance.meter-read-api.enabled", havingValue = "true")
public class FinanceMeterReadApiConfiguration {
  @Bean
  ReadMeterDirectoryHandler readMeterDirectoryHandler(
      FinanceActorGuard actors, MeterReadRepository meters) {
    return new ReadMeterDirectoryHandler(actors, meters);
  }

  @Bean
  ReadMeterAssignmentHandler readMeterAssignmentHandler(
      FinanceActorGuard actors, MeterAssignmentReadRepository assignments) {
    return new ReadMeterAssignmentHandler(actors, assignments);
  }

  @Bean
  ManageMeterCatalogHandler manageMeterCatalogHandler(
      PlatformTransactionManager manager,
      Clock clock,
      FinanceActorGuard actors,
      RequestWriteRepository requests,
      MeterWriteRepository meters,
      ObjectMapper json,
      AuditRecorder audit) {
    return new ManageMeterCatalogHandler(
        manager,
        actors,
        new ManageMeterHandler(manager, clock, requests, meters, json, audit::record));
  }
}
