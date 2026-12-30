package vn.edu.hust.dmhust.modules.finance.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.edu.hust.dmhust.modules.finance.application.obligation.ReadGeneratedObligationHandler;
import vn.edu.hust.dmhust.modules.finance.application.port.read.GeneratedObligationReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.GeneratedObligationGuard;

/**
 * Publishes C's {@link GeneratedObligationGuard} (record 29). No HTTP route; housing owns the call
 * and its wiring.
 */
@Configuration(proxyBeanMethods = false)
public class FinanceObligationGuardConfiguration {
  @Bean
  GeneratedObligationGuard generatedObligationGuard(GeneratedObligationReadRepository obligations) {
    return new ReadGeneratedObligationHandler(obligations);
  }
}
