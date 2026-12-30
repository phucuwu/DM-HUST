package vn.edu.hust.dmhust.modules.finance.infrastructure.config;

import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.metering.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "dms.finance.import-read-api.enabled", havingValue = "true")
public class FinanceImportReadApiConfiguration {
  @Bean
  ReadMeteringHandler financeImportReads(
      FinanceActorGuard actors, ImportReadRepository imports, ReadingReadRepository readings) {
    return new ReadMeteringHandler(actors, imports, readings);
  }

  @Bean
  ManageImportResourceHandler manageImportResourceHandler(
      PlatformTransactionManager manager,
      Clock clock,
      FinanceActorGuard actors,
      ImportReadRepository imports,
      EvidenceReadRepository evidence,
      ReadingSnapshotReadRepository snapshots,
      MeterWriteRepository meters,
      ImportWriteRepository writes,
      ReadingWriteRepository readings,
      ImportAcceptanceWriteRepository acceptances,
      RequestWriteRepository requests,
      ObjectMapper json,
      AuditRecorder audit) {
    var processor =
        new ReadingImportProcessor(
            manager,
            clock,
            evidence,
            imports,
            snapshots,
            meters,
            writes,
            readings,
            acceptances,
            new ManualReadingSourceValidation(json),
            audit::record);
    return new ManageImportResourceHandler(
        manager,
        actors,
        new ReadingImportCommands(manager, clock, requests, processor, json),
        imports);
  }
}
