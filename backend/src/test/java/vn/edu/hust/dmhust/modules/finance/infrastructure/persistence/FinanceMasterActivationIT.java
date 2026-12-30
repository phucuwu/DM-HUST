package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.contributor.Status;
import org.springframework.context.ConfigurableApplicationContext;
import vn.edu.hust.dmhust.modules.accommodation.application.clearance.ClearanceJobs;
import vn.edu.hust.dmhust.modules.notification.api.DebtReportController;
import vn.edu.hust.dmhust.modules.notification.application.notice.NoticeFeedJobs;
import vn.edu.hust.dmhust.modules.notification.application.reminder.ReminderJobs;
import vn.edu.hust.dmhust.support.AppRunner;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * The production master includes {@code finance/} (record 22 C-3) in C's qualified order (S2-F15
 * T242): a fresh database gets Finance after accommodation and before notification, and an existing
 * pre-Finance production database gets only the Finance changesets, under the same identities and
 * checksums, without any recorded changeset changing.
 */
class FinanceMasterActivationIT {

  private static final Pattern MODULE = Pattern.compile("^db/changelog/([a-z]+)/[^/]+\\.xml$");

  private static final List<String> QUALIFIED_ORDER =
      List.of(
          "platform",
          "identity",
          "student",
          "housing",
          "application",
          "accommodation",
          "finance",
          "notification");

  @Test
  @Tag("AC-S2-F16-003-01")
  @Tag("BR-S2-PAY-02")
  void upgradesExistingFinanceAndPreservesMeterEvidence() throws Exception {
    String url = FinanceSchemaFixtureSupport.upgradeFrom("024-finance-payment-claims.xml");
    var previous = history(url);
    UUID actor = UUID.randomUUID();
    UUID evidence = UUID.randomUUID();
    try (var c = FinanceSchemaFixtureSupport.connect(url);
        var account =
            c.prepareStatement(
                """
                INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at)
                VALUES (?,?,'STAFF','Synthetic upgrade','synthetic',now(),now())
                """);
        var file =
            c.prepareStatement(
                """
                INSERT INTO finance_evidence(id,kind,content,sha256,size_bytes,media_type,actor_id,created_at,retention_held)
                VALUES (?,'READING_SOURCE',decode('61','hex'),?,1,'text/plain',?,now(),false)
                """)) {
      account.setObject(1, actor);
      account.setString(2, actor + "@example.invalid");
      account.executeUpdate();
      file.setObject(1, evidence);
      file.setString(2, "ca978112ca1bbdcafac231b39a23dc4da786eff8147c4e72b9807785afee48bb");
      file.setObject(3, actor);
      file.executeUpdate();
    }

    FinanceSchemaFixtureSupport.migrate(url, FinanceSchemaFixtureSupport.MASTER);
    assertThat(
            rows(
                url,
                "SELECT encode(content,'hex') FROM finance_evidence WHERE id='" + evidence + "'"))
        .containsExactly("61");
    assertThat(rows(url, "SELECT count(*)::text FROM finance_payment_claim")).containsExactly("0");
    var migrated = history(url);
    assertThat(migrated.subList(0, previous.size())).isEqualTo(previous);
    assertThat(migrated.subList(previous.size(), previous.size() + 6))
        .hasSize(6)
        .allMatch(row -> row.contains("024-finance-payment-claims.xml"));
    assertThat(migrated.subList(previous.size() + 6, previous.size() + 10))
        .hasSize(4)
        .allMatch(row -> row.contains("025-finance-receiving-instructions.xml"));
    assertThat(migrated.subList(previous.size() + 10, previous.size() + 12))
        .hasSize(2)
        .allMatch(row -> row.contains("026-finance-receiving-qr.xml"));
    assertThat(migrated.subList(previous.size() + 12, previous.size() + 20))
        .hasSize(8)
        .allMatch(row -> row.contains("027-finance-bank-receipt-verification.xml"));
    FinanceSchemaFixtureSupport.migrate(url, FinanceSchemaFixtureSupport.MASTER);
    assertThat(history(url)).isEqualTo(migrated);
  }

  @Test
  @Tag("AC-S2-F16-002-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  void addsReceivingInstructionsWithoutSeedingAnAccountOnUpgrade() throws Exception {
    String url = FinanceSchemaFixtureSupport.upgradeFrom("025-finance-receiving-instructions.xml");
    var before = history(url);
    FinanceSchemaFixtureSupport.migrate(url, FinanceSchemaFixtureSupport.MASTER);
    var after = history(url);
    assertThat(after.subList(0, before.size())).isEqualTo(before);
    assertThat(after.subList(before.size(), before.size() + 4))
        .hasSize(4)
        .allMatch(entry -> entry.contains("025-finance-receiving-instructions.xml"));
    assertThat(after.subList(before.size() + 4, before.size() + 6))
        .hasSize(2)
        .allMatch(entry -> entry.contains("026-finance-receiving-qr.xml"));
    assertThat(after.subList(before.size() + 6, before.size() + 14))
        .hasSize(8)
        .allMatch(entry -> entry.contains("027-finance-bank-receipt-verification.xml"));
    assertThat(rows(url, "SELECT count(*)::text FROM finance_bank_receipt")).containsExactly("0");
    assertThat(rows(url, "SELECT count(*)::text FROM finance_receiving_qr")).containsExactly("0");
    assertThat(rows(url, "SELECT count(*)::text FROM finance_receiving_account"))
        .containsExactly("0");
    assertThat(rows(url, "SELECT count(*)::text FROM finance_receiving_instruction_version"))
        .containsExactly("0");
    FinanceSchemaFixtureSupport.migrate(url, FinanceSchemaFixtureSupport.MASTER);
    assertThat(history(url)).isEqualTo(after);
  }

  @Test
  @Tag("AC-S2-F16-004-03")
  @Tag("BR-S2-PAY-01")
  void upgradesReceiptVerificationAndPreservesReceivingHistory() throws Exception {
    String file = "027-finance-bank-receipt-verification.xml";
    String url = FinanceSchemaFixtureSupport.upgradeFrom(file);
    var prior = history(url);
    try (var c = FinanceSchemaFixtureSupport.connect(url);
        var sql = c.createStatement()) {
      sql.executeUpdate(
          """
          INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at)
          VALUES ('10000000-0000-4000-8000-000000000001','receipt-upgrade@example.invalid',
            'STAFF','Synthetic upgrade','synthetic',now(),now())
          """);
      sql.executeUpdate(
          """
          INSERT INTO finance_receiving_account(id,bank,account_number) VALUES
          ('10000000-0000-4000-8000-000000000002','MB Bank','0001'),
          ('10000000-0000-4000-8000-000000000003','MB Bank','0002')
          """);
      sql.executeUpdate(
          """
          INSERT INTO finance_receiving_instruction_version
            (id,account_id,beneficiary,effective_from,reason,recorded_by,recorded_at)
          VALUES ('10000000-0000-4000-8000-000000000004','10000000-0000-4000-8000-000000000002',
            'Synthetic account','2026-12-30T00:00:00Z','Before receipt migration',
            '10000000-0000-4000-8000-000000000001',now())
          """);
      sql.executeUpdate(
          """
          INSERT INTO finance_receiving_qr(version_id,png,recorded_by,recorded_at)
          VALUES ('10000000-0000-4000-8000-000000000004',decode('89504e47','hex'),
            '10000000-0000-4000-8000-000000000001',now())
          """);
    }
    assertThat(rows(url, "SELECT (to_regclass('finance_bank_receipt') IS NULL)::text"))
        .containsExactly("true");

    FinanceSchemaFixtureSupport.migrate(url, FinanceSchemaFixtureSupport.MASTER);
    var migrated = history(url);
    assertThat(migrated.subList(0, prior.size())).isEqualTo(prior);
    assertThat(migrated.subList(prior.size(), prior.size() + 8))
        .hasSize(8)
        .allMatch(entry -> entry.contains(file));
    assertThat(
            rows(
                url,
                "SELECT account_number FROM finance_receiving_account ORDER BY account_number"))
        .containsExactly("0001", "0002");
    assertThat(rows(url, "SELECT encode(png,'hex') FROM finance_receiving_qr"))
        .containsExactly("89504e47");
    assertThat(rows(url, "SELECT count(*)::text FROM finance_bank_receipt")).containsExactly("0");

    try (var c = FinanceSchemaFixtureSupport.connect(url);
        var insert =
            c.prepareStatement(
                """
                INSERT INTO finance_bank_receipt(id,receiving_account_id,canonical_bank_id,received_date,
                  received_at,credited_amount_vnd,bank_extract,verified_by,verified_at)
                VALUES (?,?,?,'2026-12-30','2026-12-30T12:00:00Z',100,?,
                  '10000000-0000-4000-8000-000000000001',now())
                """);
        var sql = c.createStatement()) {
      var firstAccount = UUID.fromString("10000000-0000-4000-8000-000000000002");
      var secondAccount = UUID.fromString("10000000-0000-4000-8000-000000000003");
      var firstReceipt = UUID.randomUUID();
      insert.setObject(1, firstReceipt);
      insert.setObject(2, firstAccount);
      insert.setString(3, "0007");
      insert.setBytes(4, new byte[] {1});
      assertThat(insert.executeUpdate()).isEqualTo(1);

      insert.setObject(1, UUID.randomUUID());
      assertThatThrownBy(insert::executeUpdate)
          .isInstanceOfSatisfying(
              SQLException.class, failure -> assertThat(failure.getSQLState()).isEqualTo("23505"));

      insert.setString(3, "7");
      assertThat(insert.executeUpdate()).isEqualTo(1);
      insert.setObject(1, UUID.randomUUID());
      insert.setObject(2, secondAccount);
      insert.setString(3, "0007");
      assertThat(insert.executeUpdate()).isEqualTo(1);

      insert.setObject(1, UUID.randomUUID());
      insert.setObject(2, UUID.randomUUID());
      insert.setString(3, "unknown-account");
      assertThatThrownBy(insert::executeUpdate)
          .isInstanceOfSatisfying(
              SQLException.class, failure -> assertThat(failure.getSQLState()).isEqualTo("23503"));

      insert.setObject(2, firstAccount);
      insert.setString(3, "   ");
      assertThatThrownBy(insert::executeUpdate)
          .isInstanceOfSatisfying(
              SQLException.class, failure -> assertThat(failure.getSQLState()).isEqualTo("23514"));
      insert.setString(3, null);
      assertThatThrownBy(insert::executeUpdate)
          .isInstanceOfSatisfying(
              SQLException.class, failure -> assertThat(failure.getSQLState()).isEqualTo("23502"));

      try (var active =
          c.prepareStatement(
              "INSERT INTO finance_active_receipt_posting(receipt_id,action_id) VALUES (?,?)")) {
        active.setObject(1, firstReceipt);
        active.setObject(2, UUID.randomUUID());
        assertThatThrownBy(active::executeUpdate)
            .isInstanceOfSatisfying(
                SQLException.class,
                failure -> assertThat(failure.getSQLState()).isEqualTo("23503"));
      }

      insert.setString(3, "oversize");
      insert.setBytes(4, new byte[5_000_001]);
      assertThatThrownBy(insert::executeUpdate)
          .isInstanceOfSatisfying(
              SQLException.class, failure -> assertThat(failure.getSQLState()).isEqualTo("23514"));
      assertThatThrownBy(() ->
              sql.executeUpdate("UPDATE finance_bank_receipt SET canonical_bank_id='changed'"))
          .isInstanceOfSatisfying(
              SQLException.class, failure -> assertThat(failure.getSQLState()).isEqualTo("23514"));
    }
    assertThat(rows(url, "SELECT count(*)::text FROM finance_bank_receipt")).containsExactly("3");
    FinanceSchemaFixtureSupport.migrate(url, FinanceSchemaFixtureSupport.MASTER);
    assertThat(history(url)).isEqualTo(migrated);
  }

  @Test
  @Tag("AC-S2-F16-005-01")
  @Tag("AC-S2-F16-005-02")
  @Tag("AC-S2-F16-005-03")
  @Tag("BR-S2-PAY-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  void upgradesPostingsWithoutRewritingActionsAndRejectsCompetingCorrections() throws Exception {
    String file = "028-finance-posting-corrections.xml";
    String url = FinanceSchemaFixtureSupport.upgradeFrom(file);
    var before = history(url);
    try (var connection = FinanceSchemaFixtureSupport.connect(url);
        var sql = connection.createStatement()) {
      connection.setAutoCommit(false);
      sql.executeUpdate(
          """
          INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at)
          VALUES ('10000000-0000-4000-8000-000000000001','correction@example.invalid','STAFF','Verifier','synthetic',now(),now()),
                 ('10000000-0000-4000-8000-000000000002','owner@example.invalid','STUDENT',NULL,'synthetic',now(),now());
          INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at)
          VALUES ('10000000-0000-4000-8000-000000000002','20260001','Owner','PENDING',now(),now(),now());
          INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id)
          VALUES ('10000000-0000-4000-8000-000000000003','10000000-0000-4000-8000-000000000002','2026-11-01',1,'ISSUED','10000000-0000-4000-8000-000000000004');
          INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id)
          VALUES ('10000000-0000-4000-8000-000000000004','10000000-0000-4000-8000-000000000003',1,'ISSUED','{}','{}',now(),'10000000-0000-4000-8000-000000000001');
          INSERT INTO finance_invoice(id,month_result_id,reference,issued_at,due_date,original_total,basis_revision,issued_ledger_revision)
          VALUES ('10000000-0000-4000-8000-000000000005','10000000-0000-4000-8000-000000000003','CORRECTION-TEST',now(),current_date+7,100,'10000000-0000-4000-8000-000000000004',1);
          INSERT INTO finance_payment_claim_evidence(id,content_type,content)
          VALUES ('10000000-0000-4000-8000-000000000006','image/png',decode('01','hex'));
          INSERT INTO finance_payment_claim(id,invoice_id,reported_date,reported_amount_vnd,reported_reference,submitted_at)
          VALUES ('10000000-0000-4000-8000-000000000006','10000000-0000-4000-8000-000000000005',current_date,100,'Synthetic proof',now());
          INSERT INTO finance_receiving_account(id,bank,account_number)
          VALUES ('10000000-0000-4000-8000-000000000007','MB Bank','0007');
          INSERT INTO finance_bank_receipt(id,receiving_account_id,canonical_bank_id,received_date,
            credited_amount_vnd,bank_extract,verified_by,verified_at)
          VALUES ('10000000-0000-4000-8000-000000000008','10000000-0000-4000-8000-000000000007','FT-007',
            current_date,100,decode('01','hex'),'10000000-0000-4000-8000-000000000001',now());
          INSERT INTO finance_payment_receipt(id,student_account_id,amount_vnd,recorded_by,recorded_at)
          VALUES ('10000000-0000-4000-8000-000000000008','10000000-0000-4000-8000-000000000002',100,
            '10000000-0000-4000-8000-000000000001',now());
          INSERT INTO finance_payment_posting_action(id,receipt_id,claim_id,target_invoice_id,kind,amount_vnd,expected_receipt_revision,actor_id,ledger_revision,posted_at)
          VALUES ('10000000-0000-4000-8000-000000000009','10000000-0000-4000-8000-000000000008',
            '10000000-0000-4000-8000-000000000006','10000000-0000-4000-8000-000000000005',
            'CONFIRM',100,'UNPOSTED_V1','10000000-0000-4000-8000-000000000001',2,now())
          """);
      connection.commit();
    }
    String historyQuery =
        "SELECT row_to_json(a)::text FROM finance_payment_posting_action a WHERE kind='CONFIRM'";
    var original = rows(url, historyQuery);
    assertThat(original).hasSize(1);
    FinanceSchemaFixtureSupport.migrate(url, FinanceSchemaFixtureSupport.MASTER);
    var after = history(url);
    assertThat(after.subList(0, before.size())).isEqualTo(before);
    assertThat(after.subList(before.size(), after.size()))
        .hasSize(2)
        .allMatch(row -> row.contains(file));
    assertThat(rows(url, historyQuery)).isEqualTo(original);
    try (var c = FinanceSchemaFixtureSupport.connect(url);
        var reverse =
            c.prepareStatement(
                """
                INSERT INTO finance_payment_posting_action(id,receipt_id,claim_id,source_invoice_id,kind,
                    amount_vnd,expected_receipt_revision,actor_id,ledger_revision,posted_at,corrects_action_id,reason)
                SELECT ?,receipt_id,claim_id,invoice_id,'REVERSE',amount_vnd,id::text,actor_id,3,now(),?,?
                FROM finance_payment_posting_action WHERE kind='CONFIRM'
                """)) {
      var source = UUID.fromString("10000000-0000-4000-8000-000000000009");
      reverse.setObject(1, UUID.randomUUID());
      reverse.setObject(2, source);
      reverse.setString(3, "\t\n");
      assertThatThrownBy(reverse::executeUpdate)
          .isInstanceOfSatisfying(
              SQLException.class, error -> assertThat(error.getSQLState()).isEqualTo("23514"));
      reverse.setString(3, "Wrong invoice");
      reverse.setObject(2, UUID.randomUUID());
      assertThatThrownBy(reverse::executeUpdate)
          .isInstanceOfSatisfying(
              SQLException.class, error -> assertThat(error.getSQLState()).isEqualTo("23503"));
      reverse.setObject(2, source);
      assertThat(reverse.executeUpdate()).isEqualTo(1);
      reverse.setObject(1, UUID.randomUUID());
      assertThatThrownBy(reverse::executeUpdate)
          .isInstanceOfSatisfying(
              SQLException.class, error -> assertThat(error.getSQLState()).isEqualTo("23505"));
    }
    assertThat(rows(url, historyQuery)).isEqualTo(original);
    FinanceSchemaFixtureSupport.migrate(url, FinanceSchemaFixtureSupport.MASTER);
    assertThat(history(url)).isEqualTo(after);
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  void freshMasterAppliesEveryFinanceChangesetBetweenAccommodationAndNotification()
      throws Exception {
    String url = FinanceSchemaFixtureSupport.database();
    assertThat(modules(url)).containsExactlyElementsOf(QUALIFIED_ORDER);
    assertThat(
            rows(
                url,
                "SELECT DISTINCT filename FROM databasechangelog"
                    + " WHERE filename LIKE 'db/changelog/finance/%' ORDER BY filename"))
        .containsExactlyElementsOf(
            FinanceSchemaFixtureSupport.FILES.stream()
                .map(f -> "db/changelog/finance/" + f)
                .toList());
    var applied = history(url);
    FinanceSchemaFixtureSupport.migrate(url, FinanceSchemaFixtureSupport.MASTER);
    assertThat(history(url)).isEqualTo(applied);
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  void upgradingAPreFinanceProductionDatabaseAddsOnlyFinanceAndStartsWithTheConsumersOn()
      throws Exception {
    String url = SharedPostgres.freshDatabase();
    FinanceSchemaFixtureSupport.migrate(url, FinanceSchemaFixtureSupport.PRE_FINANCE_MASTER);
    assertThat(rows(url, "SELECT (to_regclass('finance_meter') IS NULL)::text"))
        .containsExactly("true");
    var existing = history(url);
    UUID account = UUID.randomUUID();
    try (var c = FinanceSchemaFixtureSupport.connect(url);
        var s = c.createStatement()) {
      s.executeUpdate(
          "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at)"
              + " VALUES ('"
              + account
              + "','"
              + account
              + "@example.invalid','STAFF','Synthetic upgrade','synthetic',now(),now())");
    }

    FinanceSchemaFixtureSupport.migrate(url, FinanceSchemaFixtureSupport.MASTER);

    var upgraded = history(url);
    assertThat(upgraded.subList(0, existing.size())).isEqualTo(existing);
    List<String> added = upgraded.subList(existing.size(), upgraded.size());
    assertThat(added).isNotEmpty().allMatch(row -> row.contains("|db/changelog/finance/"));
    // The added Finance changesets carry the identities and checksums a fresh master records.
    var fresh = FinanceSchemaFixtureSupport.database();
    assertThat(identities(added))
        .containsExactlyElementsOf(
            identities(
                history(fresh).stream()
                    .filter(row -> row.contains("|db/changelog/finance/"))
                    .toList()));
    // History keeps the order it was applied in: notification before Finance here.
    assertThat(modules(url))
        .containsExactly(
            "platform",
            "identity",
            "student",
            "housing",
            "application",
            "accommodation",
            "notification",
            "finance");
    assertThat(rows(url, "SELECT count(*)::text FROM user_account WHERE id='" + account + "'"))
        .containsExactly("1");

    // The service starts on the upgraded database with the production configuration: Liquibase
    // applies nothing, Hibernate validates, and the three Finance consumers are switched on.
    try (ConfigurableApplicationContext app = AppRunner.start(AppRunner.database(url), null)) {
      assertThat(app.getBean(HealthEndpoint.class).healthForPath("readiness").getStatus())
          .isEqualTo(Status.UP);
      var env = app.getEnvironment();
      assertThat(env.getProperty("dms.notification.polling.finance-enabled")).isEqualTo("true");
      assertThat(env.getProperty("dms.notification.debt-report.enabled")).isEqualTo("true");
      assertThat(env.getProperty("dms.notification.reminders.enabled")).isEqualTo("true");
      assertThat(app.getBeansOfType(DebtReportController.class)).hasSize(1);
      assertThatCode(() -> app.getBean(NoticeFeedJobs.class).pollFinance())
          .doesNotThrowAnyException();
      assertThatCode(() -> app.getBean(ReminderJobs.class).remind()).doesNotThrowAnyException();
      // S2-F14 S5 reads Finance's readiness query and feed, on in production (record 33).
      assertThatCode(() -> app.getBean(ClearanceJobs.class).pollFinance())
          .doesNotThrowAnyException();
    }
    assertThat(history(url)).isEqualTo(upgraded);
  }

  /** The module folders in the order their changesets were applied, consecutive repeats merged. */
  private static List<String> modules(String url) throws Exception {
    var result = new ArrayList<String>();
    for (String filename :
        rows(url, "SELECT filename FROM databasechangelog ORDER BY orderexecuted")) {
      var m = MODULE.matcher(filename);
      if (!m.matches()) continue;
      if (result.isEmpty() || !result.getLast().equals(m.group(1))) result.add(m.group(1));
    }
    return result;
  }

  /** Each recorded changeset as {@code id|author|filename|md5sum|orderexecuted}, in order. */
  private static List<String> history(String url) throws Exception {
    return rows(
        url,
        "SELECT id || '|' || author || '|' || filename || '|' || md5sum || '|' || orderexecuted"
            + " FROM databasechangelog ORDER BY orderexecuted");
  }

  /** {@code id|author|filename|md5sum} of each row, without its position. */
  private static List<String> identities(List<String> history) {
    return history.stream().map(row -> row.substring(0, row.lastIndexOf('|'))).toList();
  }

  private static List<String> rows(String url, String sql) throws Exception {
    var result = new ArrayList<String>();
    try (var c = FinanceSchemaFixtureSupport.connect(url);
        var s = c.createStatement();
        var r = s.executeQuery(sql)) {
      while (r.next()) result.add(r.getString(1));
    }
    return result;
  }
}
