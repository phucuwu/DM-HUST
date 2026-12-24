package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.support.SharedPostgres;

/** Qualifies the proposed include order without activating Finance in the production master. */
class FinanceActivationCandidateIT {
  private static final String CANDIDATE = "finance-activation-candidate.xml";

  @Test
  @Tag("AC-S2-F15-002-01")
  void freshCandidateAppliesFinanceBeforeNotificationAndRerunsWithoutChanges() throws Exception {
    var url = SharedPostgres.freshDatabase();
    FinanceSchemaFixtureSupport.migrate(url, CANDIDATE);
    var applied = changes(url);
    assertThat(applied).anyMatch(row -> row.contains("db/changelog/finance/"));
    assertThat(applied).anyMatch(row -> row.contains("db/changelog/notification/"));
    try (var connection = FinanceSchemaFixtureSupport.connect(url);
        var statement = connection.createStatement();
        var rows =
            statement.executeQuery(
                "SELECT max(orderexecuted) FILTER (WHERE filename LIKE 'db/changelog/finance/%')"
                    + " < min(orderexecuted) FILTER (WHERE filename LIKE 'db/changelog/notification/%')"
                    + " FROM databasechangelog")) {
      assertThat(rows.next()).isTrue();
      assertThat(rows.getBoolean(1)).isTrue();
    }
    FinanceSchemaFixtureSupport.migrate(url, CANDIDATE);
    assertThat(changes(url)).isEqualTo(applied);
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  void upgradingExistingMasterPreservesItsChecksumsAndPopulatedFinanceOnRerun() throws Exception {
    var url = SharedPostgres.freshDatabase();
    FinanceSchemaFixtureSupport.migrate(url, "db/changelog/db.changelog-master.xml");
    var existing = changes(url);
    FinanceSchemaFixtureSupport.migrate(url, CANDIDATE);
    assertThat(changes(url)).containsAll(existing);
    try (var connection = FinanceSchemaFixtureSupport.connect(url);
        var statement = connection.createStatement()) {
      statement.executeUpdate(
          "INSERT INTO finance_meter(id,utility,unit,register_identity,normalized_identity,register_limit,revision)"
              + " VALUES ('00000000-0000-0000-0000-000000000242','WATER','m3','activation-proof','activation-proof',123.456789,0)");
    }
    var populated = changes(url);
    FinanceSchemaFixtureSupport.migrate(url, CANDIDATE);
    FinanceSchemaFixtureSupport.migrate(url, "db/changelog/db.changelog-master.xml");
    assertThat(changes(url)).isEqualTo(populated);
    try (var connection = FinanceSchemaFixtureSupport.connect(url);
        var statement = connection.createStatement();
        var rows =
            statement.executeQuery(
                "SELECT register_limit,revision FROM finance_meter WHERE normalized_identity='activation-proof'")) {
      assertThat(rows.next()).isTrue();
      assertThat(rows.getBigDecimal(1)).isEqualByComparingTo("123.456789");
      assertThat(rows.getLong(2)).isZero();
      assertThat(rows.next()).isFalse();
    }
  }

  private static List<String> changes(String url) throws Exception {
    var result = new ArrayList<String>();
    try (var connection = FinanceSchemaFixtureSupport.connect(url);
        var statement = connection.createStatement();
        var rows =
            statement.executeQuery(
                "SELECT id,author,filename,md5sum,orderexecuted FROM databasechangelog ORDER BY orderexecuted")) {
      while (rows.next())
        result.add(
            rows.getString(1)
                + "|"
                + rows.getString(2)
                + "|"
                + rows.getString(3)
                + "|"
                + rows.getString(4)
                + "|"
                + rows.getInt(5));
    }
    return List.copyOf(result);
  }
}
