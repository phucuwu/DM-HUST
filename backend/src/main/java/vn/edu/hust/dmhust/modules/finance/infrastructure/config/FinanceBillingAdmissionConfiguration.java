package vn.edu.hust.dmhust.modules.finance.infrastructure.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageBillingIssueHandler;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageBillingPrepareHandler;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageMonthlyChargeAdmissionHandler;
import vn.edu.hust.dmhust.modules.finance.application.billing.MonthlyChargeAdmission;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadMonthlyRentHandler;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadRoomUtilityHandler;
import vn.edu.hust.dmhust.modules.finance.application.billing.RoomUtilityShares;
import vn.edu.hust.dmhust.modules.finance.application.port.read.BillingIssueSelectionReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.MonthResultReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.RoomUtilitySourceReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.EffectiveHousingFactsPort;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyFactsPort;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyRosterPort;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.BillingBatchWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.BillingIssueWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.MonthResultWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.RequestWriteRepository;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * C's production {@link MonthlyChargeAdmission} over D's C-09 (student facts and room roster),
 * housing's FC-6 and Finance's own meter, reading and tariff snapshot, and the internal preparer
 * and issuer that use it. The billing-batch routes over them are in {@code
 * FinanceBillingBatchApiConfiguration}. Utility is shared over the whole room ({@link
 * RoomUtilityShares}).
 */
@Configuration(proxyBeanMethods = false)
public class FinanceBillingAdmissionConfiguration {
  private static final ZoneId BUSINESS_ZONE = BusinessCalendar.defaultZone();

  @Bean
  MonthlyChargeAdmission monthlyChargeAdmission(
      Clock clock,
      FinanceBillingGuard guards,
      ResidencyFactsPort residency,
      EffectiveHousingFactsPort housing,
      ResidencyRosterPort rosters,
      RoomUtilitySourceReadRepository meters,
      ObjectMapper json) {
    return new ManageMonthlyChargeAdmissionHandler(
        clock,
        guards,
        new ReadMonthlyRentHandler(residency, housing),
        housing,
        new RoomUtilityShares(new ReadRoomUtilityHandler(clock, meters), rosters, json),
        json);
  }

  @Bean
  ManageBillingPrepareHandler billingPrepareHandler(
      PlatformTransactionManager manager,
      Clock clock,
      RequestWriteRepository requests,
      BillingIssueSelectionReadRepository selections,
      MonthlyChargeAdmission admission,
      FinanceBillingGuard guards,
      MonthResultWriteRepository writes,
      BillingBatchWriteRepository batches,
      ObjectMapper json) {
    return new ManageBillingPrepareHandler(
        manager,
        clock,
        BUSINESS_ZONE,
        requests,
        selections,
        admission,
        guards,
        writes,
        batches,
        json);
  }

  @Bean
  ManageBillingIssueHandler billingIssueHandler(
      PlatformTransactionManager manager,
      Clock clock,
      RequestWriteRepository requests,
      FinanceBillingGuard guards,
      BillingIssueSelectionReadRepository selections,
      MonthResultReadRepository results,
      MonthlyChargeAdmission admission,
      BillingIssueWriteRepository issues,
      ObjectMapper json,
      AuditRecorder audit) {
    return new ManageBillingIssueHandler(
        manager,
        clock,
        BUSINESS_ZONE,
        requests,
        guards,
        selections,
        results,
        admission,
        issues,
        json,
        audit::record);
  }
}
