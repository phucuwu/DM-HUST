package vn.edu.hust.dmhust.modules.finance.infrastructure.config;

import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.billing.*;
import vn.edu.hust.dmhust.modules.finance.application.metering.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;

/**
 * The offered correction, adjustment and reopen writes (task list §2.3). Each route has its own
 * opt-in property and, like every other Finance route, is off when the property is not set to
 * {@code true}; {@code application.yml} switches them on (record 31). The recalculation goes
 * through the {@link MonthlyChargeAdmission} bean, so whatever the admission reports for rent and
 * utility applies here unchanged; a correction with an incomplete source is refused without effect.
 */
@Configuration(proxyBeanMethods = false)
public class FinanceCorrectionWriteApiConfiguration {

  static ManageAdjustmentHandler adjustments(
      PlatformTransactionManager manager,
      Clock clock,
      RequestWriteRepository requests,
      SourceCorrectionReadRepository origins,
      InvoiceReadRepository invoices,
      FinanceBillingGuard guards,
      InvoiceWriteRepository invoiceWrites,
      PostedBalanceReadRepository balances,
      PublicationWriteRepository publication,
      AdjustmentWriteRepository adjustmentWrites,
      ObjectMapper json,
      AuditRecorder audit) {
    return new ManageAdjustmentHandler(
        manager,
        clock,
        requests,
        origins,
        invoices,
        guards,
        invoiceWrites,
        balances,
        publication,
        adjustmentWrites,
        json,
        audit::record);
  }

  @Bean
  @ConditionalOnProperty(name = "dms.finance.reading-correction-api.enabled", havingValue = "true")
  ManageReadingCorrectionResourceHandler manageReadingCorrectionResourceHandler(
      PlatformTransactionManager manager,
      Clock clock,
      FinanceActorGuard actors,
      RequestWriteRepository requests,
      FinanceBillingGuard guards,
      MeterWriteRepository meters,
      ReadingReadRepository readings,
      ReadingDirectoryReadRepository directory,
      EvidenceReadRepository evidence,
      ReadingSnapshotReadRepository snapshots,
      BillingIssueSelectionReadRepository selections,
      UtilityCorrectionTargetReadRepository issued,
      UnissuedUtilityCorrectionTargetReadRepository unissued,
      SourceCorrectionWriteRepository originWrites,
      ReadingWriteRepository readingWrites,
      MonthlyChargeAdmission admission,
      MonthResultReadRepository results,
      MonthResultWriteRepository resultWrites,
      SourceCorrectionReadRepository origins,
      InvoiceReadRepository invoices,
      InvoiceWriteRepository invoiceWrites,
      PostedBalanceReadRepository balances,
      PublicationWriteRepository publication,
      AdjustmentWriteRepository adjustmentWrites,
      ObjectMapper json,
      AuditRecorder audit) {
    var sources = new ReadReadingCorrectionSourceHandler(readings, evidence, snapshots, clock);
    var scopes = new ReadCorrectionResultScopeHandler(selections, issued, unissued);
    var command =
        new ManageReadingCorrectionHandler(
            manager,
            clock,
            requests,
            guards,
            meters,
            readings,
            sources,
            scopes,
            originWrites,
            readingWrites,
            json,
            audit::record);
    var effects =
        new ManageCorrectionEffectHandler(
            manager,
            clock,
            admission,
            results,
            resultWrites,
            adjustments(
                manager,
                clock,
                requests,
                origins,
                invoices,
                guards,
                invoiceWrites,
                balances,
                publication,
                adjustmentWrites,
                json,
                audit),
            json,
            audit::record);
    return new ManageReadingCorrectionResourceHandler(
        manager, clock, actors, requests, readings, directory, sources, scopes, command, effects,
        json);
  }

  @Bean
  @ConditionalOnProperty(name = "dms.finance.adjustment-write-api.enabled", havingValue = "true")
  ManageInvoiceAdjustmentResourceHandler manageInvoiceAdjustmentResourceHandler(
      PlatformTransactionManager manager,
      Clock clock,
      FinanceActorGuard actors,
      RequestWriteRepository requests,
      InvoiceReadRepository invoices,
      SourceCorrectionReadRepository origins,
      FinanceBillingGuard guards,
      BillingIssueSelectionReadRepository selections,
      MonthlyChargeAdmission admission,
      MonthResultReadRepository results,
      MonthResultWriteRepository resultWrites,
      InvoiceWriteRepository invoiceWrites,
      PostedBalanceReadRepository balances,
      PublicationWriteRepository publication,
      AdjustmentWriteRepository adjustmentWrites,
      ObjectMapper json,
      AuditRecorder audit) {
    var adjustments =
        adjustments(
            manager,
            clock,
            requests,
            origins,
            invoices,
            guards,
            invoiceWrites,
            balances,
            publication,
            adjustmentWrites,
            json,
            audit);
    return new ManageInvoiceAdjustmentResourceHandler(
        manager,
        clock,
        actors,
        requests,
        invoices,
        origins,
        guards,
        selections,
        new ManageCorrectionEffectHandler(
            manager, clock, admission, results, resultWrites, adjustments, json, audit::record),
        adjustments,
        json);
  }

  @Bean
  @ConditionalOnProperty(name = "dms.finance.result-reopen-api.enabled", havingValue = "true")
  ManageMonthResultReopenResourceHandler manageMonthResultReopenResourceHandler(
      PlatformTransactionManager manager,
      Clock clock,
      FinanceActorGuard actors,
      RequestWriteRepository requests,
      MonthResultReadRepository results,
      SourceCorrectionReadRepository origins,
      FinanceBillingGuard guards,
      MonthResultWriteRepository writes,
      ObjectMapper json,
      AuditRecorder audit) {
    return new ManageMonthResultReopenResourceHandler(
        manager, clock, actors, requests, results, origins, guards, writes, json, audit::record);
  }

  @Bean
  @ConditionalOnProperty(name = "dms.finance.result-reopen-api.enabled", havingValue = "true")
  ManageResidencyCorrectionResourceHandler manageResidencyCorrectionResourceHandler(
      PlatformTransactionManager manager,
      Clock clock,
      FinanceActorGuard actors,
      RequestWriteRepository requests,
      MonthResultReadRepository results,
      FinanceBillingGuard guards,
      MonthlyChargeAdmission admission,
      SourceCorrectionReadRepository origins,
      SourceCorrectionWriteRepository originWrites,
      MonthResultWriteRepository resultWrites,
      InvoiceReadRepository invoices,
      InvoiceWriteRepository invoiceWrites,
      PostedBalanceReadRepository balances,
      PublicationWriteRepository publication,
      AdjustmentWriteRepository adjustmentWrites,
      AdjustmentReadRepository adjustmentReads,
      ObjectMapper json,
      AuditRecorder audit) {
    var effects =
        new ManageCorrectionEffectHandler(
            manager,
            clock,
            admission,
            results,
            resultWrites,
            adjustments(
                manager,
                clock,
                requests,
                origins,
                invoices,
                guards,
                invoiceWrites,
                balances,
                publication,
                adjustmentWrites,
                json,
                audit),
            json,
            audit::record);
    return new ManageResidencyCorrectionResourceHandler(
        manager,
        clock,
        actors,
        requests,
        results,
        guards,
        admission,
        origins,
        originWrites::insert,
        effects,
        adjustmentReads,
        json);
  }
}
