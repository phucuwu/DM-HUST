package vn.edu.hust.dmhust.modules.finance.infrastructure.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.billing.BillingBatchProjection;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageBillingBatchHandler;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageBillingIssueHandler;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageBillingPrepareHandler;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadBillingBatchHandler;
import vn.edu.hust.dmhust.modules.finance.application.port.read.BillingBatchReadRepository;
import vn.edu.hust.dmhust.modules.identity.contract.AccountStatusQuery;
import vn.edu.hust.dmhust.platform.persistence.ContentionRetry;

/**
 * The billing-batch routes (prepare, read, issue). Off unless {@code
 * dms.finance.billing-batch-api.enabled=true}; {@code application.yml} switches it on (record 31).
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "dms.finance.billing-batch-api.enabled", havingValue = "true")
public class FinanceBillingBatchApiConfiguration {
  @Bean
  BillingBatchProjection billingBatchProjection(ObjectMapper json) {
    return new BillingBatchProjection(json);
  }

  @Bean
  ReadBillingBatchHandler readBillingBatchHandler(
      FinanceActorGuard actors,
      BillingBatchReadRepository batches,
      BillingBatchProjection projection) {
    return new ReadBillingBatchHandler(actors, batches, projection);
  }

  @Bean
  ManageBillingBatchHandler manageBillingBatchHandler(
      ContentionRetry transactions,
      FinanceActorGuard actors,
      AccountStatusQuery accounts,
      ManageBillingPrepareHandler preparer,
      ManageBillingIssueHandler issuer,
      BillingBatchReadRepository batches,
      BillingBatchProjection projection) {
    return new ManageBillingBatchHandler(
        transactions, actors, accounts, preparer, issuer, batches, projection);
  }
}
