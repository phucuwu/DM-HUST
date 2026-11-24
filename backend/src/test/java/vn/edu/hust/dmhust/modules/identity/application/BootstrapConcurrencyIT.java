package vn.edu.hust.dmhust.modules.identity.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.identity.application.bootstrap.command.BootstrapAdministratorHandler;
import vn.edu.hust.dmhust.support.AppRunner;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * AC-S1-F02-001-03 (BR-AUTH-85; ERD1 §11): two bootstrap runs released together on an empty
 * database, with the same or different emails, leave exactly one administrator and one marker.
 */
class BootstrapConcurrencyIT {

  private static final int RUNS = 10;
  private static final String PASSWORD = "Initial admin passphrase 2026";

  @Test
  @Tag("AC-S1-F02-001-03")
  @Tag("BR-AUTH-85")
  void twoConcurrentBootstrapsCreateExactlyOneAdministrator() throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try (ConfigurableApplicationContext app =
        AppRunner.start(AppRunner.database(SharedPostgres.freshDatabase()), null)) {
      BootstrapAdministratorHandler bootstrap = app.getBean(BootstrapAdministratorHandler.class);
      JdbcTemplate jdbc = app.getBean(JdbcTemplate.class);
      for (int run = 0; run < RUNS; run++) {
        String first = IdentityFixtures.email("admin-a");
        String second = run % 2 == 0 ? first : IdentityFixtures.email("admin-b");
        CountDownLatch start = new CountDownLatch(1);
        List<Future<BootstrapAdministratorHandler.Outcome>> outcomes =
            List.of(
                pool.submit(() -> {
                  start.await();
                  return bootstrap.run(
                      new BootstrapAdministratorHandler.Settings(first, PASSWORD, "A"));
                }),
                pool.submit(() -> {
                  start.await();
                  return bootstrap.run(
                      new BootstrapAdministratorHandler.Settings(second, PASSWORD, "B"));
                }));
        start.countDown();
        List<BootstrapAdministratorHandler.Outcome> results =
            List.of(
                outcomes.get(0).get(60, TimeUnit.SECONDS),
                outcomes.get(1).get(60, TimeUnit.SECONDS));

        assertThat(results)
            .as("run %d", run)
            .containsExactlyInAnyOrder(
                BootstrapAdministratorHandler.Outcome.COMPLETED,
                BootstrapAdministratorHandler.Outcome.REJECTED);
        assertThat(
                jdbc.queryForObject(
                    "SELECT count(*) FROM account_role WHERE role_code = 'SYSTEM_ADMINISTRATOR'",
                    Long.class))
            .as("run %d", run)
            .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM system_bootstrap", Long.class))
            .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_account", Long.class))
            .as("run %d: the loser's account rolled back", run)
            .isEqualTo(1);

        // Back to an empty database for the next run.
        jdbc.update("DELETE FROM system_bootstrap");
        jdbc.update("DELETE FROM account_role");
        jdbc.update("DELETE FROM user_account");
      }
    } finally {
      pool.shutdownNow();
    }
  }
}
