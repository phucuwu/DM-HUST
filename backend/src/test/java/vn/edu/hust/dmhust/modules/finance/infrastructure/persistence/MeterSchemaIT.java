package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class MeterSchemaIT {
  @Test
  @Tag("AC-S2-F15-002-01")
  void createsOnlyOwnedTablesAndTechnicalSeedAndRerunsWithoutChanges() throws Exception {
    String url = FinanceSchemaFixtureSupport.database();
    try (Connection c = FinanceSchemaFixtureSupport.connect(url);
        var s = c.createStatement()) {
      List<String> tables = new ArrayList<>();
      try (var rows =
          s.executeQuery(
              "SELECT tablename FROM pg_tables WHERE schemaname='public' AND tablename LIKE 'finance_%'")) {
        while (rows.next()) tables.add(rows.getString(1));
      }
      assertThat(tables)
          .contains(
              "finance_meter",
              "finance_student_guard",
              "finance_publication_fence",
              "finance_evidence");
      try (var rows =
          s.executeQuery(
              "SELECT ledger_revision,last_notice_position,last_readiness_position FROM finance_publication_fence WHERE id=1")) {
        assertThat(rows.next()).isTrue();
        assertThat(rows.getLong(1)).isZero();
        assertThat(rows.getLong(2)).isZero();
        assertThat(rows.getLong(3)).isZero();
        assertThat(rows.next()).isFalse();
      }
      try (var rows = s.executeQuery("SELECT count(*) FROM finance_meter")) {
        rows.next();
        assertThat(rows.getInt(1)).isZero();
      }
    }
    for (String file : FinanceSchemaFixtureSupport.FILES) {
      if (getClass().getClassLoader().getResource("db/changelog/finance/" + file) != null)
        FinanceSchemaFixtureSupport.migrate(url, "db/changelog/finance/" + file);
    }
    try (Connection c = FinanceSchemaFixtureSupport.connect(url);
        var s = c.createStatement();
        var rows =
            s.executeQuery(
                "SELECT count(*)=count(DISTINCT (id,author,filename)) FROM databasechangelog")) {
      rows.next();
      assertThat(rows.getBoolean(1)).isTrue();
    }
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  void enforcesUtilityUnitPrecisionAndNormalizedUniqueness() throws Exception {
    String url = FinanceSchemaFixtureSupport.database();
    try (Connection c = FinanceSchemaFixtureSupport.connect(url);
        var s = c.createStatement()) {
      try (var r = s.executeQuery("SELECT to_regclass('finance_meter') IS NOT NULL")) {
        r.next();
        assertThat(r.getBoolean(1)).isTrue();
      }
      s.executeUpdate(
          "INSERT INTO finance_meter(id,utility,unit,register_identity,normalized_identity,register_limit,revision) VALUES ('00000000-0000-0000-0000-000000000001','ELECTRICITY','kWh','METER-A','meter-a',1000,0)");
      assertThatThrownBy(() ->
              s.executeUpdate(
                  "INSERT INTO finance_meter(id,utility,unit,register_identity,normalized_identity,revision) VALUES ('00000000-0000-0000-0000-000000000002','ELECTRICITY','kWh','meter-a','meter-a',0)"))
          .isInstanceOf(SQLException.class)
          .extracting("SQLState")
          .isEqualTo("23505");
      assertThatThrownBy(() -> s.executeUpdate("UPDATE finance_meter SET unit='m3'"))
          .isInstanceOf(SQLException.class)
          .extracting("SQLState")
          .isEqualTo("23514");
      assertThatThrownBy(() -> s.executeUpdate("UPDATE finance_meter SET register_limit=-1"))
          .isInstanceOf(SQLException.class)
          .extracting("SQLState")
          .isEqualTo("23514");
      assertThatThrownBy(
              () -> s.executeUpdate("UPDATE finance_meter SET register_limit=1000000000000"))
          .isInstanceOf(SQLException.class)
          .extracting("SQLState")
          .isEqualTo("22003");
    }
  }
}
