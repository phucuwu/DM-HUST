package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.meter.ManageMeterHandler;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;
import vn.edu.hust.dmhust.support.SharedPostgres;

class ManageMeterHandlerIT {
  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-006-05")
  void createMeterCommitsOneCanonicalIdentityAndReplaysOriginalResponse() throws Exception {
    var url = FinanceSchemaFixtureSupport.database();
    var ds =
        new DriverManagerDataSource(
            url, SharedPostgres.CONTAINER.getUsername(), SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var manager = new DataSourceTransactionManager(ds);
    var tx = new TransactionTemplate(manager);
    var named = new NamedParameterJdbcTemplate(ds);
    var handler =
        new ManageMeterHandler(
            manager,
            Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC),
            new RequestWriteRepositoryAdapter(named, JsonMapper.builder().build()),
            new MeterWriteRepositoryAdapter(named),
            JsonMapper.builder().build(),
            entry -> {});
    var actor = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic Finance','no-login',now(),now())",
        actor,
        actor + "@example.invalid");
    var request = UUID.randomUUID();
    assertThatThrownBy(
            () -> handler.create(actor, request, Meter.Utility.WATER, "m3", "W-01", null))
        .isInstanceOf(IllegalTransactionStateException.class);
    var first =
        tx.execute(s -> {
          jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR KEY SHARE", actor);
          return handler.create(
              actor, request, Meter.Utility.WATER, "m3", " W-01 ", new BigDecimal("999.125"));
        });
    var again =
        tx.execute(s -> {
          jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR KEY SHARE", actor);
          return handler.create(
              actor, request, Meter.Utility.WATER, "m3", "W-01", new BigDecimal("999.125000"));
        });
    assertThat(again.id()).isEqualTo(first.id());
    assertThat(again.identifier()).isEqualTo("W-01");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM finance_meter", Integer.class))
        .isEqualTo(1);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM finance_request", Integer.class))
        .isEqualTo(1);
    assertThatThrownBy(() ->
            tx.execute(s -> {
              jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR KEY SHARE", actor);
              return handler.create(
                  actor, request, Meter.Utility.WATER, "m3", "W-02", new BigDecimal("999.125"));
            }))
        .isInstanceOf(RuntimeException.class);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM finance_meter", Integer.class))
        .isEqualTo(1);
    var read = new MeterReadRepositoryAdapter(named).find(first.id()).orElseThrow();
    assertThat(read.normalizedIdentity()).isEqualTo(first.normalizedIdentity());
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  void failedMeterCreateRollsBackBothRequestAndEffect() throws Exception {
    var url = FinanceSchemaFixtureSupport.database();
    var ds =
        new DriverManagerDataSource(
            url, SharedPostgres.CONTAINER.getUsername(), SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var manager = new DataSourceTransactionManager(ds);
    var tx = new TransactionTemplate(manager);
    var named = new NamedParameterJdbcTemplate(ds);
    var handler =
        new ManageMeterHandler(
            manager,
            Clock.systemUTC(),
            new RequestWriteRepositoryAdapter(named, JsonMapper.builder().build()),
            new MeterWriteRepositoryAdapter(named),
            JsonMapper.builder().build(),
            entry -> {});
    var actor = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic Finance','no-login',now(),now())",
        actor,
        actor + "@example.invalid");
    var request = UUID.randomUUID();
    assertThatIllegalStateException()
        .isThrownBy(() ->
            tx.executeWithoutResult(s -> {
              jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR KEY SHARE", actor);
              handler.create(actor, request, Meter.Utility.ELECTRICITY, "kWh", "E-01", null);
              throw new IllegalStateException("Injected caller failure");
            }));
    assertThat(jdbc.queryForObject("SELECT count(*) FROM finance_request", Integer.class)).isZero();
    assertThat(jdbc.queryForObject("SELECT count(*) FROM finance_meter", Integer.class)).isZero();
  }
}
