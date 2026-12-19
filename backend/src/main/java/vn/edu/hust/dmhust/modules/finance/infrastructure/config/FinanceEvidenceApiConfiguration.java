package vn.edu.hust.dmhust.modules.finance.infrastructure.config;

import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.evidence.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.EvidenceReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;

/** Default-disabled candidate pending actual HTTP/consumer review and Finance schema activation. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "dms.finance.evidence-api.enabled", havingValue = "true")
public class FinanceEvidenceApiConfiguration {
  @Bean
  ReadFinanceEvidenceHandler readFinanceEvidenceHandler(
      FinanceActorGuard actors, EvidenceReadRepository reads) {
    return new ReadFinanceEvidenceHandler(actors, new ReadEvidenceHandler(reads));
  }

  @Bean
  ManageEvidenceResourceHandler manageEvidenceResourceHandler(
      PlatformTransactionManager manager,
      Clock clock,
      FinanceActorGuard actors,
      RequestWriteRepository requests,
      EvidenceWriteRepository writes,
      ObjectMapper json) {
    return new ManageEvidenceResourceHandler(
        manager, actors, new ManageEvidenceHandler(manager, clock, requests, writes, json));
  }
}
