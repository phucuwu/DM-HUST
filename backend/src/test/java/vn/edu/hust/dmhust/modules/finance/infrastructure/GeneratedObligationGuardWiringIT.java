package vn.edu.hust.dmhust.modules.finance.infrastructure;

import static org.assertj.core.api.Assertions.*;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.*;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.application.obligation.ReadGeneratedObligationHandler;
import vn.edu.hust.dmhust.modules.finance.contract.GeneratedObligationGuard;
import vn.edu.hust.dmhust.modules.finance.contract.ObligationChange;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * The guard is a Spring bean of the default application (no feature flag) for housing to inject,
 * with no HTTP route; housing does not call it yet.
 */
@SpringBootTest(
    properties = "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml")
@ActiveProfiles("test")
class GeneratedObligationGuardWiringIT {
  private static final String URL =
      SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml");

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry r) {
    r.add("DB_URL", () -> URL);
    r.add("DB_USERNAME", SharedPostgres.CONTAINER::getUsername);
    r.add("DB_PASSWORD", SharedPostgres.CONTAINER::getPassword);
  }

  @Autowired ApplicationContext context;
  @Autowired TransactionTemplate tx;

  @Test
  @Tag("AC-S2-F15-004-05")
  void theGuardIsOneBeanThatAnswersInTheCallersTransaction() {
    var guard = context.getBean(GeneratedObligationGuard.class);
    assertThat(guard).isInstanceOf(ReadGeneratedObligationHandler.class);
    var change =
        new ObligationChange(
            Set.of(UUID.randomUUID()),
            Set.of(),
            Set.of(),
            Instant.parse("2026-12-31T17:00:00Z"),
            Optional.empty(),
            "RENT_RATE");
    assertThatIllegalStateException().isThrownBy(() -> guard.checkChange(change));
    var check = tx.execute(s -> guard.checkChange(change));
    assertThat(check.allowed()).isTrue();
    assertThat(check.conflicts()).isEmpty();
  }
}
