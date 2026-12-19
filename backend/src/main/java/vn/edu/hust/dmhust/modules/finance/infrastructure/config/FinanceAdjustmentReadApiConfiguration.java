package vn.edu.hust.dmhust.modules.finance.infrastructure.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.billing.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.AdjustmentAtReadRepository;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(
    name = {"dms.finance.reference-api.enabled", "dms.finance.adjustment-read-api.enabled"},
    havingValue = "true")
public class FinanceAdjustmentReadApiConfiguration {
  @Bean
  ReadInvoiceAdjustmentHandler readInvoiceAdjustments(
      FinanceActorGuard actors,
      AdjustmentAtReadRepository adjustments,
      ReadFinancialReferenceHandler references,
      ManageFinancialReferenceHandler commands) {
    return new ReadInvoiceAdjustmentHandler(actors, adjustments, references, commands);
  }
}
