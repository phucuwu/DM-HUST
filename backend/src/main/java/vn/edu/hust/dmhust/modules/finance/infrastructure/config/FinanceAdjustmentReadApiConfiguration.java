package vn.edu.hust.dmhust.modules.finance.infrastructure.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.billing.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.AdjustmentAtReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.InvoiceSnapshotReadRepository;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(
    name = {"dms.finance.reference-api.enabled", "dms.finance.adjustment-read-api.enabled"},
    havingValue = "true")
public class FinanceAdjustmentReadApiConfiguration {
  @Bean
  ReadInvoiceHandler readInvoices(
      FinanceActorGuard actors,
      InvoiceSnapshotReadRepository invoices,
      ReadFinancialReferenceHandler references,
      ManageFinancialReferenceHandler commands,
      ObjectMapper json) {
    return new ReadInvoiceHandler(
        actors, invoices, references, commands, new InvoiceLineBasisDecoder(json));
  }

  @Bean
  ReadInvoiceAdjustmentHandler readInvoiceAdjustments(
      FinanceActorGuard actors,
      AdjustmentAtReadRepository adjustments,
      ReadFinancialReferenceHandler references,
      ManageFinancialReferenceHandler commands) {
    return new ReadInvoiceAdjustmentHandler(actors, adjustments, references, commands);
  }
}
