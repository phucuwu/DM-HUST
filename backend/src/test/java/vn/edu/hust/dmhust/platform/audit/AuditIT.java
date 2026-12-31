package vn.edu.hust.dmhust.platform.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.platform.web.ConflictException;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.dmhust.support.SharedPostgres;
import vn.edu.hust.fixtures.AuditedFixtureService;
import vn.edu.hust.fixtures.FixtureConfig;
import vn.edu.hust.fixtures.FixtureItem;
import vn.edu.hust.fixtures.FixtureItemRepository;

/**
 * AC-S1-F01-005-01 to 005-03, through a test-only audited service.
 *
 * <p>The pool has <b>one</b> connection. Writing the REJECTED row while the rejected transaction
 * still held its connection (nesting, FND-39) would wait for a second one and fail.
 */
@Import({FixtureConfig.class, AuditIT.FixedClock.class})
@TestPropertySource(
    properties = {
      "spring.datasource.hikari.maximum-pool-size=1",
      "spring.datasource.hikari.connection-timeout=2000"
    })
class AuditIT extends PostgresIT {

  static final Instant NOW = Instant.parse("2026-11-21T03:04:05Z");

  @TestConfiguration
  static class FixedClock {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(NOW, ZoneOffset.UTC);
    }
  }

  @Autowired AuditedFixtureService service;
  @Autowired FixtureItemRepository items;
  @Autowired AuditRecorder recorder;
  @Autowired JdbcTemplate jdbc;
  @Autowired HikariDataSource pool;
  @Autowired PlatformTransactionManager transactions;

  // AC-S1-F01-005-01 ------------------------------------------------------------------------------

  @Test
  @Tag("AC-S1-F01-005-01")
  @Tag("BR-RM-38")
  @Tag("BR-RT-10")
  @Tag("BR-AUTH-40")
  @Tag("BR-AUTH-47")
  @Tag("BR-AUTH-96")
  void aSuccessWritesExactlyOneRowWithTheChange() {
    UUID id = newItem("before");
    UUID actor = UUID.randomUUID();

    service.rename(id, "after", actor);

    assertThat(name(id)).isEqualTo("after");
    List<Map<String, Object>> rows = rows(id);
    assertThat(rows).hasSize(1);
    Map<String, Object> row = rows.get(0);
    assertThat(row)
        .containsEntry("actor_type", "USER")
        .containsEntry("actor_account_id", actor)
        .containsEntry("event_type", AuditedFixtureService.EVENT)
        .containsEntry("target_type", AuditedFixtureService.TARGET)
        .containsEntry("target_id", id.toString())
        .containsEntry("outcome", "SUCCESS");
    assertThat(row.get("reason")).isNull();
    assertThat(row.get("occurred_at")).isEqualTo(NOW.toString());
    assertThat(row.get("old_values")).isEqualTo("{\"name\": \"before\"}");
    assertThat(row.get("new_values")).isEqualTo("{\"name\": \"after\"}");
  }

  @Test
  @Tag("AC-S1-F01-005-01")
  @Tag("BR-RM-38")
  @Tag("BR-RT-10")
  @Tag("BR-AUTH-40")
  @Tag("BR-AUTH-47")
  @Tag("BR-AUTH-96")
  void aRollbackAfterTheAuditCallLeavesNoRow() {
    UUID id = newItem("before");

    assertThatThrownBy(() -> service.renameThenFail(id, "after", UUID.randomUUID()))
        .hasMessageContaining("forced rollback");

    assertThat(name(id)).isEqualTo("before");
    assertThat(rows(id)).isEmpty();
  }

  @Test
  @Tag("AC-S1-F01-005-01")
  void recordingOutsideATransactionIsRefused() {
    AuditEntry entry =
        AuditEntry.withoutAccount(
            ActorType.SYSTEM, "FIXTURE_TOUCHED", "FIXTURE_ITEM", "x", null, null);
    assertThatThrownBy(() -> recorder.record(entry))
        .isInstanceOf(IllegalTransactionStateException.class);
    assertThatThrownBy(() -> recorder.recordBatch(List.of(entry)))
        .isInstanceOf(IllegalTransactionStateException.class);
    assertThatThrownBy(() -> recorder.recordBatch(List.of()))
        .isInstanceOf(IllegalTransactionStateException.class);
  }

  @Test
  @Tag("AC-S1-F01-005-01")
  void recordBatchWritesAllColumnsMatchesSingleRecordAndRollsBack() {
    UUID targetUser = UUID.randomUUID();
    UUID targetSystem = UUID.randomUUID();
    UUID targetRollback = UUID.randomUUID();
    UUID actor = UUID.randomUUID();
    UUID corrects = UUID.randomUUID();
    Instant effectiveAt = NOW.minusSeconds(120);
    AuditEntry userEntry =
        AuditEntry.byUser(
                actor,
                "BATCH_EVENT",
                "BATCH_TARGET",
                targetUser.toString(),
                Map.of("name", "before"),
                Map.of("name", "after"))
            .withReason("Operator reason")
            .withContext(
                new AuditContext("APPLICATION", "ACCOMMODATION_STAFF", effectiveAt, corrects));
    AuditEntry systemEntry =
        AuditEntry.withoutAccount(
            ActorType.SYSTEM, "BATCH_EVENT", "BATCH_TARGET", targetSystem.toString(), null, null);

    new TransactionTemplate(transactions)
        .executeWithoutResult(status -> recorder.recordBatch(List.of(userEntry, systemEntry)));

    List<Map<String, Object>> userRows =
        jdbc.queryForList(
            "SELECT actor_type, actor_account_id, event_type, target_type, target_id, outcome,"
                + " reason, old_values::text AS old_values, new_values::text AS new_values,"
                + " domain, actor_role, corrects_event_id,"
                + " to_char(occurred_at AT TIME ZONE 'UTC', 'YYYY-MM-DD\"T\"HH24:MI:SS\"Z\"') AS"
                + " occurred_at,"
                + " to_char(effective_at AT TIME ZONE 'UTC', 'YYYY-MM-DD\"T\"HH24:MI:SS\"Z\"') AS"
                + " effective_at"
                + " FROM audit_event WHERE target_id = ?",
            targetUser.toString());
    assertThat(userRows).hasSize(1);
    assertThat(userRows.get(0))
        .containsEntry("actor_type", "USER")
        .containsEntry("actor_account_id", actor)
        .containsEntry("event_type", "BATCH_EVENT")
        .containsEntry("target_type", "BATCH_TARGET")
        .containsEntry("outcome", "SUCCESS")
        .containsEntry("reason", "Operator reason")
        .containsEntry("old_values", "{\"name\": \"before\"}")
        .containsEntry("new_values", "{\"name\": \"after\"}")
        .containsEntry("domain", "APPLICATION")
        .containsEntry("actor_role", "ACCOMMODATION_STAFF")
        .containsEntry("corrects_event_id", corrects)
        .containsEntry("occurred_at", NOW.toString())
        .containsEntry("effective_at", effectiveAt.toString());

    Map<String, Object> sysRow =
        jdbc.queryForMap(
            "SELECT actor_type, actor_account_id, reason, old_values, new_values, domain,"
                + " actor_role, effective_at, corrects_event_id FROM audit_event"
                + " WHERE target_id = ?",
            targetSystem.toString());
    assertThat(sysRow.get("actor_type")).isEqualTo("SYSTEM");
    assertThat(sysRow.get("actor_account_id")).isNull();
    assertThat(sysRow.get("reason")).isNull();
    assertThat(sysRow.get("old_values")).isNull();
    assertThat(sysRow.get("new_values")).isNull();
    assertThat(sysRow.get("domain")).isNull();
    assertThat(sysRow.get("actor_role")).isNull();
    assertThat(sysRow.get("effective_at")).isNull();
    assertThat(sysRow.get("corrects_event_id")).isNull();

    // Ordered UUIDv7 ids preserve list order.
    UUID userId =
        jdbc.queryForObject(
            "SELECT id FROM audit_event WHERE target_id = ?", UUID.class, targetUser.toString());
    UUID sysId =
        jdbc.queryForObject(
            "SELECT id FROM audit_event WHERE target_id = ?", UUID.class, targetSystem.toString());
    assertThat(userId).isLessThan(sysId);

    // Rolls back with the business transaction.
    assertThatThrownBy(() ->
            new TransactionTemplate(transactions)
                .executeWithoutResult(status -> {
                  recorder.recordBatch(
                      List.of(
                          AuditEntry.withoutAccount(
                              ActorType.SYSTEM,
                              "BATCH_EVENT",
                              "BATCH_TARGET",
                              targetRollback.toString(),
                              null,
                              null)));
                  throw new IllegalStateException("forced rollback");
                }))
        .hasMessageContaining("forced rollback");
    assertThat(rows(targetRollback)).isEmpty();
  }

  // AC-S1-F01-005-02 ------------------------------------------------------------------------------

  @Test
  @Tag("AC-S1-F01-005-02")
  @Tag("BR-RT-10")
  @Tag("BR-AUTH-86")
  void aRejectionRollsBackTheChangeAndStillLeavesARejectedRow() {
    UUID id = newItem("before");
    UUID actor = UUID.randomUUID();
    AtomicInteger activeWhenDeciding = new AtomicInteger(-1);

    assertThatThrownBy(() ->
            service.renameRejected(
                id,
                "after",
                actor,
                e -> {
                  // The platform decides on the REJECTED row after the rollback.
                  activeWhenDeciding.set(pool.getHikariPoolMXBean().getActiveConnections());
                  return AuditedFixtureService.rejectionFor(e, id, "after", actor);
                }))
        .isInstanceOf(ConflictException.class);

    assertThat(name(id)).isEqualTo("before");
    assertThat(activeWhenDeciding).hasValue(0);
    List<Map<String, Object>> rows = rows(id);
    assertThat(rows).hasSize(1);
    assertThat(rows.get(0))
        .containsEntry("outcome", "REJECTED")
        .containsEntry("reason", "FIXTURE_RENAME_BLOCKED")
        .containsEntry("actor_account_id", actor);
    assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero();
  }

  @Test
  @Tag("AC-S1-F01-005-02")
  void anUndeclaredFailureLeavesNoRow() {
    UUID id = newItem("before");

    assertThatThrownBy(() -> service.renameRejected(id, "after", null, e -> Optional.empty()))
        .isInstanceOf(ConflictException.class);

    assertThat(name(id)).isEqualTo("before");
    assertThat(rows(id)).isEmpty();
  }

  @Test
  @Tag("AC-S1-F01-005-02")
  void anAuditedOperationInsideATransactionIsRefused() {
    UUID id = newItem("before");

    assertThatThrownBy(() -> service.runInsideATransaction(id))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("inside a transaction");
    assertThat(name(id)).isEqualTo("before");
  }

  // AC-S1-F01-005-03 ------------------------------------------------------------------------------

  @Test
  @Tag("AC-S1-F01-005-03")
  void actionsWithoutAnAccountStoreTheSourceAndNoAccount() {
    for (ActorType type : List.of(ActorType.SYSTEM, ActorType.SEED, ActorType.BOOTSTRAP)) {
      UUID target = UUID.randomUUID();
      service.recordWithoutAccount(type, target);

      List<Map<String, Object>> rows = rows(target);
      assertThat(rows).as(type.name()).hasSize(1);
      assertThat(rows.get(0)).containsEntry("actor_type", type.name());
      assertThat(rows.get(0).get("actor_account_id")).isNull();
    }
  }

  @Test
  @Tag("AC-S1-F01-005-03")
  void theActorAccountIsRequiredExactlyForAUser() {
    assertThatThrownBy(() -> AuditEntry.byUser(null, "E", "T", "1", null, null))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> AuditEntry.withoutAccount(ActorType.USER, "E", "T", "1", null, null))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @Tag("AC-S1-F01-005-03")
  void theDatabaseRejectsARowThatBreaksTheActorRule() throws Exception {
    String userWithoutAccount = insert("'USER'", "NULL", "'SUCCESS'");
    String systemWithAccount = insert("'SYSTEM'", "'" + UUID.randomUUID() + "'", "'SUCCESS'");
    try (Connection c = SharedPostgres.connect(SharedPostgres.CONTAINER.getJdbcUrl());
        Statement s = c.createStatement()) {
      for (String sql : List.of(userWithoutAccount, systemWithAccount)) {
        assertThatThrownBy(() -> s.execute(sql))
            .isInstanceOf(SQLException.class)
            .hasMessageContaining("ck_audit_event_actor_account");
      }
      // The same statement with a valid actor is accepted, so the rejections above are the CHECK.
      s.execute(insert("'SYSTEM'", "NULL", "'SUCCESS'"));
    }
  }

  static String insert(String actorType, String actorAccount, String outcome) {
    return "INSERT INTO audit_event (id, occurred_at, actor_type, actor_account_id, event_type,"
        + " target_type, target_id, outcome) VALUES ('"
        + UUID.randomUUID()
        + "', now(), "
        + actorType
        + ", "
        + actorAccount
        + ", 'DIRECT_INSERT', 'TEST', '"
        + UUID.randomUUID()
        + "', "
        + outcome
        + ")";
  }

  // Helpers ---------------------------------------------------------------------------------------

  private UUID newItem(String name) {
    UUID id = UUID.randomUUID();
    items.save(new FixtureItem(id, name));
    return id;
  }

  private String name(UUID id) {
    return jdbc.queryForObject("SELECT name FROM fixture_item WHERE id = ?", String.class, id);
  }

  private List<Map<String, Object>> rows(UUID target) {
    return jdbc.queryForList(
        "SELECT actor_type, actor_account_id, event_type, target_type, target_id, outcome, reason,"
            + " to_char(occurred_at AT TIME ZONE 'UTC', 'YYYY-MM-DD\"T\"HH24:MI:SS\"Z\"') AS"
            + " occurred_at, old_values::text AS old_values, new_values::text AS new_values"
            + " FROM audit_event WHERE target_id = ?",
        target.toString());
  }
}
