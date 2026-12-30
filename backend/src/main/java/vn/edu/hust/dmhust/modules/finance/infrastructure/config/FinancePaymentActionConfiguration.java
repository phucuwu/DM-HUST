package vn.edu.hust.dmhust.modules.finance.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import vn.edu.hust.dmhust.modules.finance.application.payment.ManagePaymentActionHandler;
import vn.edu.hust.dmhust.modules.finance.application.port.read.InvoiceReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PaymentActionReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPosting;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentActionWriteRepository;

/**
 * Publishes the minimal F16 posting-action command (record 31). No HTTP route: F16's student and
 * staff workflow calls it from its own application code.
 */
@Configuration(proxyBeanMethods = false)
public class FinancePaymentActionConfiguration {
  @Bean
  ManagePaymentActionHandler managePaymentActionHandler(
      PlatformTransactionManager manager,
      PaymentActionReadRepository reads,
      InvoiceReadRepository invoices,
      PaymentActionWriteRepository writes,
      ReceiptPosting posting) {
    return new ManagePaymentActionHandler(manager, reads, invoices, writes, posting);
  }
}
