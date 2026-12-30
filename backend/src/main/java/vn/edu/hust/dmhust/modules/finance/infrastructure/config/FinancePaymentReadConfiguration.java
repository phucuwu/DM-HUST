package vn.edu.hust.dmhust.modules.finance.infrastructure.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadPaymentHistoryHandler;
import vn.edu.hust.dmhust.modules.finance.application.port.read.InvoiceSnapshotReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PaymentHistoryReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

@Configuration(proxyBeanMethods = false)
public class FinancePaymentReadConfiguration {
  @Bean
  ReadPaymentHistoryHandler readPaymentHistory(
      PlatformTransactionManager manager,
      PaymentHistoryReadRepository history,
      Permissions permissions,
      IdentityQueries identity,
      StudentEligibility students,
      PostedBalanceQuery balances,
      InvoiceSnapshotReadRepository invoices,
      Clock clock,
      BusinessCalendar calendar) {
    return new ReadPaymentHistoryHandler(
        manager,
        history,
        permissions,
        identity,
        students,
        balances,
        invoices,
        clock,
        calendar.zone());
  }
}
