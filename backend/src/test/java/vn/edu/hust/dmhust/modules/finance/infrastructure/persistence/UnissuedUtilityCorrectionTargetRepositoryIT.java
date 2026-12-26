package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.application.port.read.UnissuedUtilityCorrectionTargetReadRepository.*;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.UnissuedUtilityCorrectionTargetReadRepositoryAdapter;
import vn.edu.hust.dmhust.support.SharedPostgres;

/** Actual PostgreSQL synthetic result identities, not successful billing or source admission. */
class UnissuedUtilityCorrectionTargetRepositoryIT {
  private static final LocalDate MONTH = LocalDate.of(2026, 11, 1);
  private static final Instant AT = Instant.parse("2026-12-01T00:00:00Z");

  private record Fixture(
      JdbcTemplate jdbc,
      TransactionTemplate tx,
      UUID actor,
      UnissuedUtilityCorrectionTargetReadRepositoryAdapter adapter) {}

  private Fixture fixture() throws Exception {
    var ds =
        new DriverManagerDataSource(
            FinanceSchemaFixtureSupport.database(),
            SharedPostgres.CONTAINER.getUsername(),
            SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    var actor = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic Finance','no-login',now(),now())",
        actor,
        actor + "@example.invalid");
    return new Fixture(
        jdbc,
        tx,
        actor,
        new UnissuedUtilityCorrectionTargetReadRepositoryAdapter(
            new NamedParameterJdbcTemplate(ds)));
  }

  private record Stored(
      UUID id, UUID student, LocalDate month, String state, long revision, UUID revisionId) {
    Target target() {
      return new Target(id, student, month, State.valueOf(state), revision, revisionId);
    }
  }

  private Stored insert(Fixture f, int ordinal, LocalDate month, String state, String basis) {
    var student = new UUID(0, ordinal);
    f.jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,password_hash,created_at,updated_at) VALUES (?,?,'STUDENT','synthetic',now(),now()) ON CONFLICT (id) DO NOTHING",
        student,
        student + "@example.invalid");
    f.jdbc.update(
        "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at) VALUES (?,?,'Synthetic correction scope','PENDING',now(),now(),now()) ON CONFLICT (account_id) DO NOTHING",
        student,
        "scope-" + ordinal);
    var stored = new Stored(UUID.randomUUID(), student, month, state, 3, UUID.randomUUID());
    f.tx.executeWithoutResult(s -> {
      f.jdbc.update(
          "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES (?,?,?,3,?,?)",
          stored.id,
          student,
          month,
          state,
          stored.revisionId);
      f.jdbc.update(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,3,?,CAST(? AS jsonb),'{\"complete\":false}',?,?)",
          stored.revisionId,
          stored.id,
          state,
          basis,
          Timestamp.from(AT),
          f.actor);
    });
    return stored;
  }

  private ScopeUnavailableException rejected(
      Fixture f, Set<UUID> rooms, Meter.Utility utility, LocalDate from, LocalDate until) {
    var found =
        catchThrowable(
            () -> f.tx.executeWithoutResult(s -> f.adapter.targets(rooms, utility, from, until)));
    assertThat(found).isInstanceOf(ScopeUnavailableException.class);
    return (ScopeUnavailableException) found;
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("BR-RT-03")
  void currentPreviewAndNoChargeRemainUnknownEvenWhenOpaqueBasisLooksUnrelated() throws Exception {
    var f = fixture();
    var room = UUID.randomUUID();
    var zero =
        insert(
            f,
            2,
            MONTH,
            "NO_CHARGE",
            "{\"version\":\"F15-SOURCE-ADMISSION-v1\",\"lines\":[],\"sources\":{}}");
    var preview =
        insert(
            f,
            1,
            MONTH,
            "PREVIEW",
            "{\"roomId\":\"" + UUID.randomUUID() + "\",\"kind\":\"ELECTRICITY\"}");
    insert(f, 3, MONTH, "ISSUED", "{}");
    insert(f, 1, MONTH.minusMonths(1), "PREVIEW", "{}");
    insert(f, 1, MONTH.plusMonths(1), "NO_CHARGE", "{}");
    for (var utility : Meter.Utility.values()) {
      var error = rejected(f, Set.of(room), utility, MONTH, MONTH.plusMonths(1));
      assertThat(error.reason()).isEqualTo(Reason.UNKNOWN_PERSISTED_SCOPE);
      assertThat(error.sample()).containsExactly(preview.target(), zero.target());
    }
    f.tx.executeWithoutResult(s -> {
      assertThat(f.adapter.targets(Set.of(), Meter.Utility.WATER, MONTH, MONTH.plusMonths(1)))
          .isEmpty();
      assertThat(
              f.adapter.targets(
                  Set.of(room), Meter.Utility.WATER, MONTH.plusMonths(2), MONTH.plusMonths(3)))
          .isEmpty();
    });
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("BR-RT-03")
  void resultOverflowReturnsOnlyAnExplicitlyIncompleteStableDiagnosticSample() throws Exception {
    var f = fixture();
    var expected = new ArrayList<Target>();
    for (int i = 252; i >= 1; i--) {
      var stored = insert(f, i, MONTH, i % 2 == 0 ? "NO_CHARGE" : "PREVIEW", "{}");
      if (i <= 251) expected.add(stored.target());
    }
    Collections.reverse(expected);
    var error =
        rejected(f, Set.of(UUID.randomUUID()), Meter.Utility.WATER, MONTH, MONTH.plusMonths(1));
    assertThat(error.reason()).isEqualTo(Reason.TARGET_LIMIT_EXCEEDED);
    assertThat(error.sample()).containsExactlyElementsOf(expected);
    assertThat(error.sample()).hasSize(251);
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_month_result", Integer.class))
        .isEqualTo(252);
  }
}
