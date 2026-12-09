package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.FinanceBillingGuardAdapter;
import vn.edu.hust.dmhust.support.LockWaits;
import vn.edu.hust.dmhust.support.SharedPostgres;

class FinanceBillingGuardIT {
  private record Fixture(
      JdbcTemplate jdbc, TransactionTemplate tx, FinanceBillingGuardAdapter guard, UUID student) {}

  private Fixture fixture() throws Exception {
    String url = FinanceSchemaFixtureSupport.database();
    var ds =
        new DriverManagerDataSource(
            url, SharedPostgres.CONTAINER.getUsername(), SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    UUID id = UUID.randomUUID();
    insertStudent(jdbc, id);
    return new Fixture(
        jdbc, tx, new FinanceBillingGuardAdapter(new NamedParameterJdbcTemplate(ds)), id);
  }

  private void insertStudent(JdbcTemplate jdbc, UUID id) {
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,password_hash,created_at,updated_at) VALUES (?,?,'STUDENT','synthetic-no-login',now(),now())",
        id,
        id + "@example.invalid");
    jdbc.update(
        "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at) VALUES (?,?,'Synthetic','PENDING',now(),now(),now())",
        id,
        id.toString().substring(0, 20));
  }

  private void lockParent(Fixture f) {
    f.jdbc.queryForList(
        "SELECT account_id FROM student WHERE account_id=? FOR KEY SHARE", f.student);
  }

  @Test
  @Tag("AC-S2-F15-009-02")
  void rollbackDoesNotLeaveAClaimedGuardAndRetryUsesRealRows() throws Exception {
    var f = fixture();
    assertThatThrownBy(() ->
            f.tx.executeWithoutResult(status -> {
              lockParent(f);
              f.guard.lock(Set.of(f.student));
              throw new IllegalStateException("Injected failure");
            }))
        .isInstanceOf(IllegalStateException.class);
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_student_guard", Integer.class))
        .isZero();
    f.tx.executeWithoutResult(status -> {
      lockParent(f);
      f.guard.lock(Set.of(f.student));
      f.guard.lock(Set.of(f.student));
    });
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_student_guard", Integer.class))
        .isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F15-009-02")
  void concurrentWriterWaitsForCommitRatherThanReadingPastTheGuard() throws Exception {
    var f = fixture();
    f.tx.executeWithoutResult(status -> {
      lockParent(f);
      f.guard.lock(Set.of(f.student));
    });
    var held = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      try {
        var first =
            pool.submit(() ->
                f.tx.executeWithoutResult(status -> {
                  lockParent(f);
                  f.guard.lock(Set.of(f.student));
                  held.countDown();
                  await(release);
                }));
        assertThat(held.await(5, TimeUnit.SECONDS)).isTrue();
        var second =
            pool.submit(() ->
                f.tx.executeWithoutResult(status -> {
                  lockParent(f);
                  f.guard.lock(Set.of(f.student));
                }));
        LockWaits.awaitWaiters(f.jdbc, 1);
        assertThat(second).isNotDone();
        release.countDown();
        first.get(10, TimeUnit.SECONDS);
        second.get(10, TimeUnit.SECONDS);
      } finally {
        release.countDown();
        pool.shutdownNow();
      }
    }
  }

  @Test
  @Tag("AC-S2-F15-009-02")
  void reversedRequestLocksTheLowerDatabaseUuidBeforeWaitingOnTheHigherOne() throws Exception {
    var f = fixture();
    var low = UUID.fromString("7fffffff-ffff-ffff-ffff-ffffffffffff");
    var high = UUID.fromString("80000000-0000-0000-0000-000000000000");
    insertStudent(f.jdbc, low);
    insertStudent(f.jdbc, high);
    var descending = new LinkedHashSet<>(List.of(high, low));
    f.tx.executeWithoutResult(s -> {
      lockParents(f, low, high);
      f.guard.lock(descending);
    });
    var held = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      try {
        var blocker =
            pool.submit(() ->
                f.tx.executeWithoutResult(s -> {
                  lockParents(f, low, high);
                  f.guard.lock(Set.of(high));
                  held.countDown();
                  await(release);
                }));
        assertThat(held.await(5, TimeUnit.SECONDS)).isTrue();
        var contender =
            pool.submit(() ->
                f.tx.executeWithoutResult(s -> {
                  lockParents(f, low, high);
                  f.guard.lock(descending);
                }));
        LockWaits.awaitWaiters(f.jdbc, 1);
        assertThatThrownBy(() ->
                f.jdbc.queryForList(
                    "SELECT student_account_id FROM finance_student_guard WHERE student_account_id=? FOR UPDATE NOWAIT",
                    low))
            .rootCause()
            .isInstanceOf(java.sql.SQLException.class)
            .extracting("SQLState")
            .isEqualTo("55P03");
        release.countDown();
        blocker.get(10, TimeUnit.SECONDS);
        contender.get(10, TimeUnit.SECONDS);
      } finally {
        release.countDown();
      }
    }
  }

  private void lockParents(Fixture f, UUID low, UUID high) {
    f.jdbc.queryForList(
        "SELECT account_id FROM student WHERE account_id IN (?,?) ORDER BY account_id FOR KEY SHARE",
        low,
        high);
  }

  private static void await(CountDownLatch latch) {
    try {
      if (!latch.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Latch timed out");
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }
}
