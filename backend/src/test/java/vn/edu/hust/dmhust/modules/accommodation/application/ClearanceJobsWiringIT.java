package vn.edu.hust.dmhust.modules.accommodation.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import vn.edu.hust.dmhust.modules.accommodation.application.clearance.ClearanceJobs;
import vn.edu.hust.dmhust.modules.finance.application.clearance.ReadStayFinancialReadinessHandler;
import vn.edu.hust.dmhust.modules.finance.contract.FinancialReadinessQuery;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * S2-F14 T139: with the clearance jobs on, as {@code application.yml} sets them, the application
 * starts with Finance's real readiness query and no double of it. Its own database, and the context
 * is closed afterwards, so its scheduled jobs never touch another test's rows.
 */
@SpringBootTest(properties = "dms.accommodation.clearance.enabled=true")
@ActiveProfiles("test")
@DirtiesContext
class ClearanceJobsWiringIT {

  private static final String URL = SharedPostgres.freshDatabase();

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    registry.add("DB_URL", () -> URL);
    registry.add("DB_USERNAME", SharedPostgres.CONTAINER::getUsername);
    registry.add("DB_PASSWORD", SharedPostgres.CONTAINER::getPassword);
  }

  @Autowired private ApplicationContext context;
  @Autowired private Environment environment;

  @Test
  @Tag("AC-S2-F14-006-03")
  void theJobsStartOnFinancesRealReadinessQuery() {
    assertThat(environment.getProperty("dms.accommodation.clearance.enabled")).isEqualTo("true");
    assertThat(context.getBeansOfType(ClearanceJobs.class)).hasSize(1);
    assertThat(context.getBeansOfType(FinancialReadinessQuery.class).values())
        .singleElement()
        .isInstanceOf(ReadStayFinancialReadinessHandler.class);
  }

  @Test
  @Tag("AC-S2-F14-006-03")
  void theApplicationDefaultTurnsTheJobsOn() throws Exception {
    try (var yaml = getClass().getResourceAsStream("/application.yml")) {
      assertThat(new String(yaml.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8))
          .contains("enabled: ${DMS_ACCOMMODATION_CLEARANCE_ENABLED:true}");
    }
  }
}
