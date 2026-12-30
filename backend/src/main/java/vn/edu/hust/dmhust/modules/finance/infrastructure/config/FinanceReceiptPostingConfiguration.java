package vn.edu.hust.dmhust.modules.finance.infrastructure.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.payment.ManageReceiptPostingHandler;
import vn.edu.hust.dmhust.modules.finance.application.port.read.InvoiceReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ReceiptActionReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPosting;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.InvoiceWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.RequestWriteRepository;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;

/**
 * Publishes C's {@link ReceiptPosting} (record 29 P-1 to P-7). No HTTP route: C-F16 calls it from
 * its own application code inside its own transaction.
 */
@Configuration(proxyBeanMethods = false)
public class FinanceReceiptPostingConfiguration {
  @Bean
  ReceiptPosting receiptPosting(
      PlatformTransactionManager manager,
      Clock clock,
      RequestWriteRepository requests,
      InvoiceReadRepository invoices,
      FinanceBillingGuard billingGuard,
      InvoiceWriteRepository invoiceLocks,
      ReceiptActionReadRepository actions,
      PublicationWriteRepository publication,
      ObjectMapper json,
      AuditRecorder audit) {
    return new ManageReceiptPostingHandler(
        manager,
        clock,
        requests,
        invoices,
        billingGuard,
        invoiceLocks,
        actions,
        publication,
        json,
        audit::record);
  }
}
