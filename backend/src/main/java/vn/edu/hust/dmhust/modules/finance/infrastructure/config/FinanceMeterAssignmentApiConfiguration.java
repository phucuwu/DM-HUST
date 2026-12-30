package vn.edu.hust.dmhust.modules.finance.infrastructure.config;

import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.meter.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "dms.finance.assignment-api.enabled", havingValue = "true")
public class FinanceMeterAssignmentApiConfiguration {
  @Bean
  ReadOriginalMeterAssignmentHandler readOriginalMeterAssignmentHandler(
      FinanceActorGuard actors, MeterAssignmentReadRepository assignments) {
    return new ReadOriginalMeterAssignmentHandler(actors, assignments);
  }

  @Bean
  ManageMeterAssignmentResourceHandler manageMeterAssignmentResourceHandler(
      PlatformTransactionManager manager,
      Clock clock,
      FinanceActorGuard actors,
      RequestWriteRepository requests,
      MeterAssignmentWriteRepository assignments,
      MeterWriteRepository meters,
      MeterReadRepository reads,
      EvidenceReadRepository evidence,
      vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery rooms,
      ObjectMapper json,
      AuditRecorder audit) {
    return new ManageMeterAssignmentResourceHandler(
        manager,
        actors,
        new ManageMeterAssignmentHandler(
            manager, clock, requests, assignments, json, audit::record),
        meters,
        reads,
        evidence,
        rooms);
  }
}
