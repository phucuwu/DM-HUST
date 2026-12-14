package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.sql.*;
import java.util.UUID;
import org.junit.jupiter.api.*;
import vn.edu.hust.dmhust.support.SharedPostgres;

class FinancialReferenceSchemaIT {
  private static final String CHANGE = "db/changelog/finance/018-finance-financial-reference.xml";

  @Test
  @Tag("AC-S2-F15-008-03")
  void freshSchemaEnforcesImmutableCutScopeAndFiniteNonnegativeValues() throws Exception {
    var url = FinanceSchemaFixtureSupport.database();
    var id = UUID.randomUUID();
    try (var connection = FinanceSchemaFixtureSupport.connect(url);
        var sql = connection.createStatement()) {
      sql.executeUpdate(
          "INSERT INTO finance_financial_reference VALUES ('"
              + id
              + "','2026-12-01T00:00:00Z',0,repeat('a',64),'2026-12-01T00:00:00Z',NULL)");
      assertThatThrownBy(() ->
              sql.executeUpdate(
                  "INSERT INTO finance_financial_reference SELECT * FROM finance_financial_reference WHERE id='"
                      + id
                      + "'"))
          .isInstanceOf(SQLException.class)
          .extracting(e -> ((SQLException) e).getSQLState())
          .isEqualTo("23505");
      for (var update :
          new String[] {
            "UPDATE finance_financial_reference SET ledger_revision=1 WHERE id='" + id + "'",
            "DELETE FROM finance_financial_reference WHERE id='" + id + "'"
          })
        assertThatThrownBy(() -> sql.executeUpdate(update))
            .isInstanceOf(SQLException.class)
            .extracting(e -> ((SQLException) e).getSQLState())
            .isEqualTo("23514");
      for (var values :
          new String[] {
            "'2026-12-01T00:00:00Z',-1,repeat('a',64),'2026-12-01T00:00:00Z'",
            "'2026-12-02T00:00:00Z',0,repeat('a',64),'2026-12-01T00:00:00Z'",
            "'infinity',0,repeat('a',64),'infinity'",
            "'2026-12-01T00:00:00Z',0,'invalid','2026-12-01T00:00:00Z'"
          })
        assertThatThrownBy(() ->
                sql.executeUpdate(
                    "INSERT INTO finance_financial_reference VALUES ('"
                        + UUID.randomUUID()
                        + "',"
                        + values
                        + ",NULL)"))
            .isInstanceOf(SQLException.class)
            .extracting(e -> ((SQLException) e).getSQLState())
            .isEqualTo("23514");
    }
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  void upgradingExistingFinancePrefixPreservesRowsAndRerunsExactlyOnce() throws Exception {
    var url = SharedPostgres.freshDatabase();
    FinanceSchemaFixtureSupport.migrate(url, "db/changelog/db.changelog-master.xml");
    for (var file : FinanceSchemaFixtureSupport.FILES) {
      if (file.startsWith("018-")) break;
      FinanceSchemaFixtureSupport.migrate(url, "db/changelog/finance/" + file);
    }
    var id = UUID.randomUUID();
    try (var connection = FinanceSchemaFixtureSupport.connect(url);
        var sql = connection.createStatement()) {
      sql.executeUpdate(
          "INSERT INTO finance_financial_reference VALUES ('"
              + id
              + "','2026-12-01T00:00:00Z',0,repeat('a',64),'2026-12-01T00:00:00Z',NULL)");
      sql.executeUpdate(
          "INSERT INTO finance_meter(id,utility,unit,register_identity,normalized_identity,register_limit,revision) VALUES ('"
              + id
              + "','WATER','m3','synthetic-reference-upgrade','synthetic-reference-upgrade',NULL,0)");
    }
    FinanceSchemaFixtureSupport.migrate(url, CHANGE);
    FinanceSchemaFixtureSupport.migrate(url, CHANGE);
    try (var connection = FinanceSchemaFixtureSupport.connect(url);
        var sql = connection.createStatement()) {
      try (var row =
          sql.executeQuery(
              "SELECT register_identity,register_limit,revision FROM finance_meter WHERE id='"
                  + id
                  + "'")) {
        assertThat(row.next()).isTrue();
        assertThat(row.getString(1)).isEqualTo("synthetic-reference-upgrade");
        assertThat(row.getBigDecimal(2)).isNull();
        assertThat(row.getLong(3)).isZero();
      }
      try (var row =
          sql.executeQuery(
              "SELECT count(*) FROM databasechangelog WHERE filename='" + CHANGE + "'")) {
        assertThat(row.next()).isTrue();
        assertThat(row.getInt(1)).isEqualTo(2);
      }
      try (var row =
          sql.executeQuery(
              "SELECT count(*) FROM finance_financial_reference WHERE id='"
                  + id
                  + "' AND ledger_revision=0 AND authorized_context_hash=repeat('a',64) AND as_of='2026-12-01T00:00:00Z'::timestamptz")) {
        assertThat(row.next()).isTrue();
        assertThat(row.getInt(1)).isEqualTo(1);
      }
    }
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  void invalidLegacyInfiniteTimeBlocksValidationWithoutChangingItsEvidence() throws Exception {
    var url = SharedPostgres.freshDatabase();
    FinanceSchemaFixtureSupport.migrate(url, "db/changelog/db.changelog-master.xml");
    for (var file : FinanceSchemaFixtureSupport.FILES) {
      if (file.startsWith("018-")) break;
      FinanceSchemaFixtureSupport.migrate(url, "db/changelog/finance/" + file);
    }
    var id = UUID.randomUUID();
    try (var connection = FinanceSchemaFixtureSupport.connect(url);
        var sql = connection.createStatement()) {
      sql.executeUpdate(
          "INSERT INTO finance_financial_reference VALUES ('"
              + id
              + "','infinity',0,repeat('a',64),'infinity',NULL)");
    }
    assertThatThrownBy(() -> FinanceSchemaFixtureSupport.migrate(url, CHANGE))
        .hasStackTraceContaining("ck_finance_reference_finite");
    try (var connection = FinanceSchemaFixtureSupport.connect(url);
        var sql = connection.createStatement();
        var row =
            sql.executeQuery(
                "SELECT as_of::text,created_at::text FROM finance_financial_reference WHERE id='"
                    + id
                    + "'")) {
      assertThat(row.next()).isTrue();
      assertThat(row.getString(1)).isEqualTo("infinity");
      assertThat(row.getString(2)).isEqualTo("infinity");
    }
  }
}
