package vn.edu.hust.dmhust.modules.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.contract.AccountLifecycle;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.support.AppRunner;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * US-S1-F02-008 on a database of its own, where the number of Active administrators is known: the
 * last one cannot be deactivated, sequentially (AC-S1-F02-008-01) or in a race (AC-S1-F02-008-02).
 */
class LastAdministratorIT {

  private static ConfigurableApplicationContext app;
  private static JdbcTemplate jdbc;
  private static AccountLifecycle lifecycle;
  private static SessionWriteRepository statements;

  @BeforeAll
  static void start() {
    app = AppRunner.start(AppRunner.database(SharedPostgres.freshDatabase()), null);
    jdbc = app.getBean(JdbcTemplate.class);
    lifecycle = app.getBean(AccountLifecycle.class);
    statements = app.getBean(SessionWriteRepository.class);
  }

  @AfterAll
  static void stop() {
    app.close();
  }

  @Test
  @Tag("AC-S1-F02-008-01")
  @Tag("AC-S2-F12-012-02")
  @Tag("BR-AUTH-63")
  @Tag("BR-AUTH-64")
  void theOnlyActiveAdministratorCannotBeDeactivatedEvenByItself() {
    retireEveryAdministrator();
    UUID admin = administrator();
    UUID session = UUID.randomUUID();
    statements.openSession(session, admin, UUID.randomUUID().toString(), Instant.now());
    UUID other =
        new IdentityFixtures(jdbc)
            .staff(IdentityFixtures.email("hm"), "pw-irrelevant", false, RoleCode.HOUSING_MANAGER);

    for (UUID actor : List.of(admin, other)) {
      DomainException refused =
          catchThrowableOfType(
              DomainException.class,
              () -> lifecycle.deactivate(actor, admin, "Synthetic test reason"));
      assertThat(refused.code()).isEqualTo(IdentityErrorCode.LAST_ADMINISTRATOR.name());
      assertThat(refused.kind()).isEqualTo(vn.edu.hust.dmhust.platform.error.ErrorKind.CONFLICT);
    }
    assertThat(
            jdbc.queryForObject(
                "SELECT is_active FROM user_account WHERE id = ?", Boolean.class, admin))
        .isTrue();
    assertThat(statements.touchSession(session, admin, Instant.now()))
        .as("session works")
        .isPresent();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_event WHERE event_type = 'ACCOUNT_DEACTIVATED'"
                    + " AND outcome = 'REJECTED' AND reason = 'LAST_ADMINISTRATOR'"
                    + " AND target_id = ?",
                Long.class,
                admin.toString()))
        .isEqualTo(2);
    // AC-S2-F12-012-02: each refusal leaves only its REJECTED entry, no SUCCESS one.
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_event WHERE event_type = 'ACCOUNT_DEACTIVATED'"
                    + " AND outcome = 'SUCCESS' AND target_id = ?",
                Long.class,
                admin.toString()))
        .isZero();
  }

  @Test
  @Tag("AC-S1-F02-008-01")
  @Tag("BR-AUTH-63")
  @Tag("BR-AUTH-64")
  void anotherAccountIsDeactivatedWithItsSessions() {
    retireEveryAdministrator();
    UUID admin = administrator();
    UUID staff =
        new IdentityFixtures(jdbc)
            .staff(IdentityFixtures.email("fin"), "pw-irrelevant", false, RoleCode.FINANCE_STAFF);
    UUID session = UUID.randomUUID();
    statements.openSession(session, staff, UUID.randomUUID().toString(), Instant.now());

    lifecycle.deactivate(admin, staff, "Synthetic test reason");

    assertThat(
            jdbc.queryForObject(
                "SELECT is_active FROM user_account WHERE id = ?", Boolean.class, staff))
        .isFalse();
    assertThat(
            jdbc.queryForObject(
                "SELECT revocation_reason FROM dms_session WHERE id = ?", String.class, session))
        .isEqualTo("DEACTIVATED");
  }

  @Test
  @Tag("AC-S1-F02-008-02")
  @Tag("BR-AUTH-63")
  @Tag("BR-AUTH-64")
  @Tag("BR-AUTH-67")
  void twoAdministratorsDeactivatingEachOtherTogetherLeaveOne() throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      for (int run = 0; run < 50; run++) {
        retireEveryAdministrator();
        UUID a = administrator();
        UUID b = administrator();
        CountDownLatch start = new CountDownLatch(1);
        Future<IdentityErrorCode> first = pool.submit(() -> attempt(start, a, b));
        Future<IdentityErrorCode> second = pool.submit(() -> attempt(start, b, a));
        start.countDown();
        List<IdentityErrorCode> outcomes =
            java.util.Arrays.asList(
                first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS));

        assertThat(outcomes)
            .as("run %d: one success (null) and one LAST_ADMINISTRATOR", run)
            .containsExactlyInAnyOrder(null, IdentityErrorCode.LAST_ADMINISTRATOR);
        assertThat(activeAdministrators()).as("run %d", run).isEqualTo(1);
      }
    } finally {
      pool.shutdownNow();
    }
  }

  private static IdentityErrorCode attempt(CountDownLatch start, UUID actor, UUID target)
      throws InterruptedException {
    start.await();
    try {
      lifecycle.deactivate(actor, target, "Synthetic test reason");
      return null;
    } catch (DomainException e) {
      return IdentityErrorCode.valueOf(e.code());
    }
  }

  private static UUID administrator() {
    return new IdentityFixtures(jdbc)
        .staff(
            IdentityFixtures.email("admin"), "pw-irrelevant", false, RoleCode.SYSTEM_ADMINISTRATOR);
  }

  /** Makes the next test start with no Active administrator. */
  private static void retireEveryAdministrator() {
    jdbc.update(
        "UPDATE user_account SET is_active = false, deactivated_at = now() WHERE is_active AND id IN"
            + " (SELECT account_id FROM account_role WHERE role_code = 'SYSTEM_ADMINISTRATOR')");
  }

  private static long activeAdministrators() {
    return jdbc.queryForObject(
        "SELECT count(*) FROM account_role r JOIN user_account a ON a.id = r.account_id"
            + " WHERE r.role_code = 'SYSTEM_ADMINISTRATOR' AND a.is_active",
        Long.class);
  }
}
