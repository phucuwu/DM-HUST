package vn.edu.hust.dmhust.modules.finance.infrastructure.config;

import java.time.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.meter.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/** Candidate only; F15-REP-01 consumer/lead review gates production activation. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "dms.finance.meter-replacement-api.enabled", havingValue = "true")
public class FinanceMeterReplacementApiConfiguration {
  @Bean
  ManageMeterReplacementResourceHandler manageMeterReplacementResourceHandler(
      PlatformTransactionManager manager,
      Clock clock,
      FinanceActorGuard actors,
      RequestWriteRepository requests,
      MeterAssignmentWriteRepository assignments,
      MeterWriteRepository meterWrites,
      MeterReadRepository meters,
      MeterAssignmentReadRepository current,
      MeterReplacementReadRepository protection,
      EvidenceReadRepository evidence,
      ReadingSnapshotReadRepository snapshots,
      ReadingWriteRepository readings,
      ObjectMapper json,
      AuditRecorder audit) {
    return new ManageMeterReplacementResourceHandler(
        manager,
        actors,
        new ManageMeterReplacementHandler(
            manager,
            clock,
            BusinessCalendar.defaultZone(),
            requests,
            assignments,
            meterWrites,
            meters,
            current,
            protection,
            evidence,
            snapshots,
            readings,
            json,
            audit::record));
  }
}
