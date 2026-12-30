package vn.edu.hust.dmhust.modules.notification.support;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.notification.ResidencyAuditScopeAdapter;
import vn.edu.hust.dmhust.modules.application.infrastructure.notification.ApplicationAuditScopeAdapter;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.notification.contract.AccommodationAuditScope;
import vn.edu.hust.dmhust.modules.notification.contract.AccommodationOutcomeFeed;
import vn.edu.hust.dmhust.modules.notification.contract.ApplicationOutcomeFeed;
import vn.edu.hust.dmhust.platform.mail.MailPort;

/**
 * Test-scope doubles of B's and D's feeds (S2-F17 T010), so that the tests of 2.08's own rules
 * choose the outcomes. The real feeds are proven with the real producers' commands in {@code
 * ApplicationNoticeIT} (B) and {@code AccommodationOutcomeFeedIT} (D). C's {@code
 * PostedBalanceQuery} is doubled here too (T025) so that the HTTP tests choose the balances; the
 * Finance tables are in the master changelog (record 22 C-3), and {@code DebtReportPostedBalanceIT}
 * and {@code ReminderPostedBalanceIT} run against C's real implementation.
 */
@TestConfiguration
public class NotificationTestConfig {

  /** B's 2.04 outcomes. */
  public static final FakeOutcomeFeed APPLICATIONS = new FakeOutcomeFeed();

  /** D's 2.05 outcomes. */
  public static final FakeOutcomeFeed RESIDENCY = new FakeOutcomeFeed();

  /** Primary over B's real feed, which {@code ApplicationOutcomeFeedIT} tests. */
  @Bean
  @Primary
  ApplicationOutcomeFeed fakeApplicationOutcomeFeed() {
    return APPLICATIONS::readAfter;
  }

  /**
   * Primary over D's real feed ({@code AccommodationOutcomeFeedAdapter}, record 22 D-2), which
   * {@code AccommodationOutcomeFeedIT} tests with the real 2.05 commands.
   */
  @Bean
  @Primary
  AccommodationOutcomeFeed fakeAccommodationOutcomeFeed() {
    return RESIDENCY::readAfter;
  }

  /** Audit entry ids that D's scope check accepts, as {@code staffAccountId:auditEventId}. */
  public static final Set<String> RESIDENCY_IN_SCOPE = ConcurrentHashMap.newKeySet();

  /**
   * Records that D's scope check accepts for failure-queue entries (T123), as {@code
   * staffAccountId:recordType:recordRef}.
   */
  public static final Set<String> RESIDENCY_RECORDS_IN_SCOPE = ConcurrentHashMap.newKeySet();

  /**
   * Takes D's real RESIDENCY check and B's real APPLICATION check out of this context, so {@link
   * #fakeResidencyAuditScope} and {@link #fakeApplicationAuditScope} are the only beans of their
   * domains: 2.08 keys its scope checks by domain, and a second bean of one domain would fail the
   * context. {@code @Primary} would not help, because 2.08 injects every bean of the type. The real
   * checks are tested on their own in {@code ResidencyAuditScopeIT} and {@code
   * ApplicationAuditScopeIT}.
   */
  @Bean
  static BeanDefinitionRegistryPostProcessor withoutRealAuditScopes() {
    return registry -> {
      for (String name : registry.getBeanDefinitionNames()) {
        String type = registry.getBeanDefinition(name).getBeanClassName();
        if (ResidencyAuditScopeAdapter.class.getName().equals(type)
            || ApplicationAuditScopeAdapter.class.getName().equals(type)) {
          registry.removeBeanDefinition(name);
        }
      }
    };
  }

  /** D's 2.05 scope check (S2-F17 T040). */
  @Bean
  AccommodationAuditScope fakeResidencyAuditScope() {
    return new AccommodationAuditScope() {
      @Override
      public String domain() {
        return "RESIDENCY";
      }

      @Override
      public Set<UUID> inScope(UUID staffAccountId, Collection<UUID> auditEventIds) {
        return auditEventIds.stream()
            .filter(id -> RESIDENCY_IN_SCOPE.contains(staffAccountId + ":" + id))
            .collect(Collectors.toSet());
      }

      @Override
      public boolean recordInScope(UUID staffAccountId, String recordType, String recordRef) {
        return RESIDENCY_RECORDS_IN_SCOPE.contains(
            staffAccountId + ":" + recordType + ":" + recordRef);
      }
    };
  }

  /**
   * Records that the APPLICATION double accepts, as {@code staffAccountId:recordType:recordRef}
   * (T043). Empty by default, so every APPLICATION entry and record stays out of scope unless a
   * test adds it; B's real rule ("all", S2-F13 notification-producer §1) is not modelled: NOT RUN.
   */
  public static final Set<String> APPLICATION_RECORDS_IN_SCOPE = ConcurrentHashMap.newKeySet();

  /** A test-scope 2.04 scope check that accepts only the records a test names (T043). */
  @Bean
  AccommodationAuditScope fakeApplicationAuditScope() {
    return new AccommodationAuditScope() {
      @Override
      public String domain() {
        return "APPLICATION";
      }

      @Override
      public Set<UUID> inScope(UUID staffAccountId, Collection<UUID> auditEventIds) {
        return Set.of();
      }

      @Override
      public boolean recordInScope(UUID staffAccountId, String recordType, String recordRef) {
        return APPLICATION_RECORDS_IN_SCOPE.contains(
            staffAccountId + ":" + recordType + ":" + recordRef);
      }
    };
  }

  /** Every email the notification tests send (T106); tests reset it. */
  public static final RecordingMailPort MAIL = new RecordingMailPort();

  @Bean
  @Primary
  MailPort recordingMailPort() {
    return MAIL;
  }

  /** C's 2.06 posted balances (T025). */
  public static final FakePostedBalanceQuery BALANCES = new FakePostedBalanceQuery();

  @Bean
  @Primary
  PostedBalanceQuery fakePostedBalanceQuery() {
    return BALANCES;
  }
}
