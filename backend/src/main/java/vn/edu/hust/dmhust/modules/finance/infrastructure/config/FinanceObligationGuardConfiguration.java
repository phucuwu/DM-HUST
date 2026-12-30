package vn.edu.hust.dmhust.modules.finance.infrastructure.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.edu.hust.dmhust.modules.finance.application.obligation.ReadGeneratedObligationHandler;
import vn.edu.hust.dmhust.modules.finance.application.port.read.GeneratedObligationReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.EffectiveHousingFactsPort;
import vn.edu.hust.dmhust.modules.finance.contract.GeneratedObligationGuard;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyFactsPort;

/**
 * Publishes C's {@link GeneratedObligationGuard} (record 29). No HTTP route; housing calls it
 * through its own probe. NO_CHARGE results without retained rooms are attributed through residency
 * (C-09) and housing history (FC-6).
 */
@Configuration(proxyBeanMethods = false)
public class FinanceObligationGuardConfiguration {
  @Bean
  GeneratedObligationGuard generatedObligationGuard(
      GeneratedObligationReadRepository obligations,
      ResidencyFactsPort residency,
      EffectiveHousingFactsPort housing,
      Clock clock) {
    return new ReadGeneratedObligationHandler(obligations, residency, housing, clock);
  }
}
