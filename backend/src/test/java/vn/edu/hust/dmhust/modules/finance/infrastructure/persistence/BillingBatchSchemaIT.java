package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * B-1 batch tables (020) and the R-8 read indexes (021) on real PostgreSQL: fresh master and an
 * upgrade of an existing Finance database that keeps its rows and records each changeset once.
 */
class BillingBatchSchemaIT {
  private static final String BATCH = "db/changelog/finance/020-finance-billing-batch.xml";
  private static final String INDEXES = "db/changelog/finance/021-finance-guard-read-indexes.xml";
  private static final String OPERATION = "BILLING_PREPARE_ADMITTED_V1";
  private static final LocalDate MONTH = LocalDate.of(2027, 3, 1);

  private record Db(JdbcTemplate jdbc, TransactionTemplate tx) {}

  /** A student with a PREVIEW result, a staff actor and its completed prepare request. */
  private record Rows(UUID actor, UUID student, UUID result, UUID revision, UUID request) {}

  private static Db db(String url) {
    var ds =
        new DriverManagerDataSource(
            url, SharedPostgres.CONTAINER.getUsername(), SharedPostgres.CONTAINER.getPassword());
    return new Db(
        new JdbcTemplate(ds), new TransactionTemplate(new DataSourceTransactionManager(ds)));
  }

  private static Rows rows(Db db) {
    UUID actor = UUID.randomUUID(), student = UUID.randomUUID();
    UUID result = UUID.randomUUID(), revision = UUID.randomUUID(), request = UUID.randomUUID();
    db.jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic staff','synthetic',now(),now())",
        actor,
        actor + "@example.invalid");
    db.jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,password_hash,created_at,updated_at) VALUES (?,?,'STUDENT','synthetic',now(),now())",
        student,
        student + "@example.invalid");
    db.jdbc.update(
        "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at) VALUES (?,?,'Synthetic','PENDING',now(),now(),now())",
        student,
        student.toString().replace("-", "").substring(0, 20));
    db.tx.executeWithoutResult(s -> {
      db.jdbc.update(
          "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES (?,?,?,1,'PREVIEW',?)",
          result,
          student,
          MONTH,
          revision);
      db.jdbc.update(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,'PREVIEW','{}','{\"complete\":true}',now(),?)",
          revision,
          result,
          actor);
      db.jdbc.update(
          "INSERT INTO finance_request(actor_id,operation,resource_key,request_id,payload_sha256,response_json,created_at) VALUES (?,?,?,?,repeat('a',64),'{}',now())",
          actor,
          OPERATION,
          MONTH.toString(),
          request);
    });
    return new Rows(actor, student, result, revision, request);
  }

  private static void batch(Db db, Rows r, UUID id, int count) {
    db.jdbc.update(
        "INSERT INTO finance_billing_batch(id,billing_month,batch_revision,prepared_by,prepared_at,request_actor,request_operation,request_resource,request_id,selected_count) VALUES (?,?,'rev-1',?,now(),?,?,?,?,?)",
        id,
        MONTH,
        r.actor(),
        r.actor(),
        OPERATION,
        MONTH.toString(),
        r.request(),
        count);
  }

  private static void batchCase(Db db, Rows r, UUID batch, String state, boolean preserved) {
    db.jdbc.update(
        "INSERT INTO finance_billing_batch_case(batch_id,student_account_id,result_id,result_revision,result_revision_id,state_at_prepare,preserved_completed) VALUES (?,?,?,1,?,?,?)",
        batch,
        r.student(),
        r.result(),
        r.revision(),
        state,
        preserved);
  }

  private static void refuses(
      String state, org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
    assertThatThrownBy(action)
        .rootCause()
        .isInstanceOf(java.sql.SQLException.class)
        .extracting("SQLState")
        .isEqualTo(state);
  }

  private static List<String> indexes(Db db) {
    return db.jdbc.queryForList(
        "SELECT indexname FROM pg_indexes WHERE indexname IN ('ix_finance_line_room_type_month','ix_finance_month_result_no_charge','ix_finance_outcome_owner_stream') ORDER BY indexname",
        String.class);
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-05")
  void freshSchemaKeepsOneImmutableBatchPerRequestAndCasesBoundToTheirResultRevision()
      throws Exception {
    var db = db(FinanceSchemaFixtureSupport.database());
    var r = rows(db);
    UUID id = UUID.randomUUID();
    batch(db, r, id, 1);
    batchCase(db, r, id, "PREVIEW", false);

    refuses("23505", () -> batch(db, r, UUID.randomUUID(), 1));
    refuses("23505", () -> batchCase(db, r, id, "PREVIEW", false));
    refuses("23514", () -> db.jdbc.update("UPDATE finance_billing_batch SET batch_revision='x'"));
    refuses("23514", () -> db.jdbc.update("DELETE FROM finance_billing_batch"));
    refuses(
        "23514",
        () -> db.jdbc.update("UPDATE finance_billing_batch_case SET preserved_completed=false"));
    refuses("23514", () -> db.jdbc.update("DELETE FROM finance_billing_batch_case"));

    var other = rows(db);
    UUID second = UUID.randomUUID();
    refuses("23514", () -> batch(db, other, second, 0));
    refuses("23514", () -> batch(db, other, second, 251));
    batch(db, other, second, 1);
    // The case must name the result revision with its actual state, and a preview is not preserved.
    refuses("23503", () -> batchCase(db, other, second, "ISSUED", true));
    refuses("23514", () -> batchCase(db, other, second, "PREVIEW", true));
    // A batch must come from a completed request of its own preparer.
    refuses(
        "23503",
        () ->
            db.jdbc.update(
                "INSERT INTO finance_billing_batch VALUES (?,?,'r',?,now(),?,?,?,?,1)",
                UUID.randomUUID(),
                MONTH,
                other.actor(),
                other.actor(),
                OPERATION,
                MONTH.toString(),
                UUID.randomUUID()));
    refuses(
        "23514",
        () ->
            db.jdbc.update(
                "INSERT INTO finance_billing_batch VALUES (?,?,'r',?,now(),?,?,?,?,1)",
                UUID.randomUUID(),
                MONTH.plusDays(1),
                other.actor(),
                other.actor(),
                OPERATION,
                MONTH.toString(),
                other.request()));
    assertThat(indexes(db))
        .containsExactly(
            "ix_finance_line_room_type_month",
            "ix_finance_month_result_no_charge",
            "ix_finance_outcome_owner_stream");
  }

  @Test
  @Tag("AC-S2-F15-006-05")
  @Tag("AC-S2-F15-004-05")
  void upgradingAnExistingFinanceDatabaseKeepsItsRowsAndAppliesEachChangesetOnce()
      throws Exception {
    var url = FinanceSchemaFixtureSupport.upgradeFrom("020-finance-billing-batch.xml");
    var db = db(url);
    assertThat(
            db.jdbc.queryForObject(
                "SELECT to_regclass('finance_billing_batch') IS NULL", Boolean.class))
        .isTrue();
    var r = rows(db);

    for (int i = 0; i < 2; i++) {
      FinanceSchemaFixtureSupport.migrate(url, BATCH);
      FinanceSchemaFixtureSupport.migrate(url, INDEXES);
    }

    assertThat(
            db.jdbc.queryForObject(
                "SELECT count(*) FROM finance_month_result WHERE id=? AND state='PREVIEW'",
                Integer.class,
                r.result()))
        .isOne();
    assertThat(
            db.jdbc.queryForObject(
                "SELECT count(*) FROM databasechangelog WHERE filename=?", Integer.class, BATCH))
        .isEqualTo(15);
    assertThat(
            db.jdbc.queryForObject(
                "SELECT count(*) FROM databasechangelog WHERE filename=?", Integer.class, INDEXES))
        .isEqualTo(3);
    UUID id = UUID.randomUUID();
    batch(db, r, id, 1);
    batchCase(db, r, id, "PREVIEW", false);
    assertThat(indexes(db)).hasSize(3);
  }
}
