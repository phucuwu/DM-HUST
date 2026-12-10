package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;
import vn.edu.hust.dmhust.support.SharedPostgres;

class RequestRepositoryIT {
  private static final Instant AT = Instant.parse("2026-12-01T00:00:00Z");

  private record Fixture(
      String url,
      JdbcTemplate jdbc,
      TransactionTemplate tx,
      FinanceRequest request,
      RequestWriteRepositoryAdapter requests,
      MeterWriteRepositoryAdapter meters) {}

  private Fixture fixture(boolean current) throws Exception {
    String url;
    if (current) url = FinanceSchemaFixtureSupport.database();
    else {
      url = SharedPostgres.freshDatabase();
      FinanceSchemaFixtureSupport.migrate(url, "db/changelog/db.changelog-master.xml");
      for (String file : FinanceSchemaFixtureSupport.FILES) {
        if (file.equals("013-finance-request-completion.xml")) break;
        FinanceSchemaFixtureSupport.migrate(url, "db/changelog/finance/" + file);
      }
    }
    var ds =
        new DriverManagerDataSource(
            url, SharedPostgres.CONTAINER.getUsername(), SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var named = new NamedParameterJdbcTemplate(ds);
    var actor = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic Finance','no-login',now(),now())",
        actor,
        actor + "@example.invalid");
    return new Fixture(
        url,
        jdbc,
        new TransactionTemplate(new DataSourceTransactionManager(ds)),
        new FinanceRequest(actor, "METER_CREATE", "meters", UUID.randomUUID(), "a".repeat(64), AT),
        new RequestWriteRepositoryAdapter(named, JsonMapper.builder().build()),
        new MeterWriteRepositoryAdapter(named));
  }

  private void parents(Fixture f) {
    f.jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR KEY SHARE", f.request.actor());
  }

  private String createMeter(Fixture f, UUID id) {
    f.meters.insert(Meter.create(id, Meter.Utility.WATER, "m3", id.toString(), null));
    return "{\"meterId\":\"" + id + "\"}";
  }

  @Test
  @Tag("AC-S2-F15-006-05")
  void claimEffectAndResponseCommitTogetherAndReplayCannotRewriteTheResult() throws Exception {
    var f = fixture(true);
    assertThatThrownBy(() ->
            f.tx.executeWithoutResult(s -> {
              parents(f);
              assertThat(f.requests.claim(f.request)).isEmpty();
              createMeter(f, UUID.randomUUID());
              // Deliberately omit completion: the deferred constraint must roll back the effect
              // too.
            }))
        .rootCause()
        .isInstanceOf(java.sql.SQLException.class)
        .extracting("SQLState")
        .isEqualTo("23514");
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_request", Integer.class))
        .isZero();
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_meter", Integer.class)).isZero();
    assertThatIllegalStateException()
        .isThrownBy(() ->
            f.tx.executeWithoutResult(s -> {
              parents(f);
              assertThat(f.requests.claim(f.request)).isEmpty();
              f.requests.complete(f.request, createMeter(f, UUID.randomUUID()));
              throw new IllegalStateException("Injected interruption");
            }));
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_request", Integer.class))
        .isZero();
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_meter", Integer.class)).isZero();
    UUID meter = UUID.randomUUID();
    String original =
        f.tx.execute(s -> {
          parents(f);
          assertThat(f.requests.claim(f.request)).isEmpty();
          var response = createMeter(f, meter);
          f.requests.complete(f.request, response);
          return response;
        });
    var repeated =
        f.tx.execute(s -> {
          parents(f);
          return f.requests.claim(f.request).orElseThrow();
        });
    var json = JsonMapper.builder().build();
    assertThat(json.readTree(repeated)).isEqualTo(json.readTree(original));
    var changed =
        new FinanceRequest(
            f.request.actor(),
            f.request.operation(),
            f.request.resourceKey(),
            f.request.requestId(),
            "b".repeat(64),
            AT.plusSeconds(1));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> f.tx.execute(s -> f.requests.claim(changed)))
        .withMessage("IDEMPOTENCY_CONFLICT");
    assertThatIllegalStateException()
        .isThrownBy(() -> f.tx.executeWithoutResult(s -> f.requests.complete(f.request, "{}")));
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_meter", Integer.class)).isOne();
    assertThatThrownBy(() -> f.jdbc.update("UPDATE finance_request SET response_json='{}'"))
        .rootCause()
        .isInstanceOf(java.sql.SQLException.class)
        .extracting("SQLState")
        .isEqualTo("23514");
    assertThatThrownBy(() -> f.jdbc.update("DELETE FROM finance_request"))
        .rootCause()
        .isInstanceOf(java.sql.SQLException.class)
        .extracting("SQLState")
        .isEqualTo("23514");
    // The same UUID in a different operation/resource has its own replay scope.
    f.tx.executeWithoutResult(s -> {
      parents(f);
      var scoped =
          new FinanceRequest(
              f.request.actor(),
              "OTHER_OPERATION",
              f.request.resourceKey(),
              f.request.requestId(),
              f.request.payloadSha256(),
              AT);
      assertThat(f.requests.claim(scoped)).isEmpty();
      f.requests.complete(scoped, "{\"scope\":\"other\"}");
    });
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_request", Integer.class))
        .isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F15-006-05")
  void concurrentDuplicateWaitsAndReturnsTheCommittedResponseWithOneEffect() throws Exception {
    var f = fixture(true);
    var claimed = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    var started = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      var first =
          pool.submit(() ->
              f.tx.execute(s -> {
                parents(f);
                assertThat(f.requests.claim(f.request)).isEmpty();
                var response = createMeter(f, UUID.randomUUID());
                f.requests.complete(f.request, response);
                claimed.countDown();
                try {
                  if (!release.await(10, TimeUnit.SECONDS))
                    throw new IllegalStateException("Test release timed out");
                } catch (InterruptedException interrupted) {
                  Thread.currentThread().interrupt();
                  throw new IllegalStateException(interrupted);
                }
                return response;
              }));
      try {
        assertThat(claimed.await(10, TimeUnit.SECONDS)).isTrue();
        var second =
            pool.submit(() ->
                f.tx.execute(s -> {
                  parents(f);
                  started.countDown();
                  return f.requests.claim(f.request).orElseThrow();
                }));
        assertThat(started.await(10, TimeUnit.SECONDS)).isTrue();
        assertThatThrownBy(() -> second.get(200, TimeUnit.MILLISECONDS))
            .isInstanceOf(TimeoutException.class);
        release.countDown();
        var json = JsonMapper.builder().build();
        assertThat(json.readTree(second.get(10, TimeUnit.SECONDS)))
            .isEqualTo(json.readTree(first.get(10, TimeUnit.SECONDS)));
      } finally {
        release.countDown();
      }
    }
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_request", Integer.class))
        .isOne();
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_meter", Integer.class)).isOne();
  }

  @Test
  @Tag("AC-S2-F15-006-05")
  void upgradePreservesCompletedResponsesAndAppliesDeferredChecksToNewClaims() throws Exception {
    var f = fixture(false);
    f.jdbc.update(
        "INSERT INTO finance_request(actor_id,operation,resource_key,request_id,payload_sha256,response_json,created_at) VALUES (?,?,?,?,?,CAST(? AS jsonb),?)",
        f.request.actor(),
        f.request.operation(),
        f.request.resourceKey(),
        f.request.requestId(),
        f.request.payloadSha256(),
        "{\"legacy\":true}",
        Timestamp.from(AT));
    FinanceSchemaFixtureSupport.migrate(
        f.url, "db/changelog/finance/013-finance-request-completion.xml");
    var response = f.tx.execute(s -> f.requests.claim(f.request).orElseThrow());
    assertThat(JsonMapper.builder().build().readTree(response).get("legacy").booleanValue())
        .isTrue();
    assertThat(
            f.jdbc
                .queryForObject("SELECT created_at FROM finance_request", Timestamp.class)
                .toInstant())
        .isEqualTo(AT);
    var pending =
        new FinanceRequest(
            f.request.actor(), "OTHER", "meters", UUID.randomUUID(), "a".repeat(64), AT);
    assertThatThrownBy(() -> f.tx.executeWithoutResult(s -> f.requests.claim(pending)))
        .rootCause()
        .isInstanceOf(java.sql.SQLException.class)
        .extracting("SQLState")
        .isEqualTo("23514");
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_request", Integer.class))
        .isOne();
  }
}
