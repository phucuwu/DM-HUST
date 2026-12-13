package vn.edu.hust.dmhust.modules.finance.infrastructure;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.identity.contract.*;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * Real published identity status/role/permission producers; only the caller session is synthetic.
 */
class FinanceActorGuardIT extends PostgresIT {
  @Autowired FinanceActorGuard guard;
  @Autowired JdbcTemplate jdbc;
  @Autowired PlatformTransactionManager manager;
  @MockitoBean IdentityQueries identity;
  private final List<UUID> createdAccounts = new ArrayList<>();

  @AfterEach
  void cleanSyntheticAccounts() {
    for (var account : createdAccounts) {
      jdbc.update("DELETE FROM account_role WHERE account_id=?", account);
      jdbc.update("DELETE FROM user_account WHERE id=?", account);
    }
  }

  private UUID actor() {
    var id = UUID.randomUUID();
    createdAccounts.add(id);
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic Finance','no-login',now(),now())",
        id,
        id + "@example.invalid");
    jdbc.update(
        "INSERT INTO account_role(account_id,role_code,classification,assigned_at) VALUES (?,'FINANCE_STAFF','STAFF',now())",
        id);
    when(identity.current())
        .thenReturn(
            Optional.of(
                new CurrentAccount(
                    id,
                    UUID.randomUUID(),
                    Classification.STAFF,
                    Set.of(RoleCode.FINANCE_STAFF),
                    false)));
    return id;
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void realRoleAndStatusProducersRejectStaleCallerClaims() {
    var actor = actor();
    var tx = new TransactionTemplate(manager);
    assertThat(guard.requireRead(Operation.FINANCE_METER_READ)).isEqualTo(actor);
    var allowed = tx.execute(s -> guard.requireMutation(Operation.FINANCE_METER_MANAGE));
    assertThat(allowed).isEqualTo(actor);
    jdbc.update("DELETE FROM account_role WHERE account_id=?", actor);
    assertThatThrownBy(() -> guard.requireRead(Operation.FINANCE_METER_READ))
        .isInstanceOf(AccessDeniedException.class);
    assertThatThrownBy(() -> tx.execute(s -> guard.requireMutation(Operation.FINANCE_METER_MANAGE)))
        .isInstanceOf(AccessDeniedException.class);
    jdbc.update(
        "INSERT INTO account_role(account_id,role_code,classification,assigned_at) VALUES (?,'FINANCE_STAFF','STAFF',now())",
        actor);
    jdbc.update("UPDATE user_account SET is_active=false,deactivated_at=now() WHERE id=?", actor);
    assertThatThrownBy(() -> guard.requireRead(Operation.FINANCE_METER_READ))
        .isInstanceOf(AccessDeniedException.class);
    assertThatThrownBy(() -> tx.execute(s -> guard.requireMutation(Operation.FINANCE_METER_MANAGE)))
        .isInstanceOf(AccessDeniedException.class);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void mutationHoldsRealAccountShareLockUntilCallerTransactionEnds() throws Exception {
    var actor = actor();
    var locked = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    try (var executor = Executors.newSingleThreadExecutor()) {
      var guarded =
          executor.submit(() ->
              new TransactionTemplate(manager)
                  .execute(s -> {
                    var admitted = guard.requireMutation(Operation.FINANCE_METER_MANAGE);
                    locked.countDown();
                    try {
                      if (!release.await(10, TimeUnit.SECONDS))
                        throw new IllegalStateException("Caller release timed out");
                    } catch (InterruptedException e) {
                      Thread.currentThread().interrupt();
                      throw new IllegalStateException(e);
                    }
                    return admitted;
                  }));
      try {
        assertThat(locked.await(10, TimeUnit.SECONDS)).isTrue();
        assertThatThrownBy(() ->
                new TransactionTemplate(manager)
                    .executeWithoutResult(s -> {
                      jdbc.execute("SET LOCAL lock_timeout='250ms'");
                      jdbc.update(
                          "UPDATE user_account SET is_active=false,deactivated_at=now() WHERE id=?",
                          actor);
                    }))
            .isInstanceOf(CannotAcquireLockException.class);
      } finally {
        release.countDown();
      }
      assertThat(guarded.get(10, TimeUnit.SECONDS)).isEqualTo(actor);
    }
    assertThat(
            jdbc.update(
                "UPDATE user_account SET is_active=false,deactivated_at=now() WHERE id=?", actor))
        .isEqualTo(1);
    assertThatThrownBy(() -> guard.requireRead(Operation.FINANCE_METER_READ))
        .isInstanceOf(AccessDeniedException.class);
  }
}
