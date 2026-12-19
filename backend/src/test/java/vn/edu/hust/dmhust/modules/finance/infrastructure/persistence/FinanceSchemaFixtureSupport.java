package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import vn.edu.hust.dmhust.support.SharedPostgres;

/** Real PostgreSQL prefix tests; does not modify or substitute the production master. */
final class FinanceSchemaFixtureSupport {
  static final List<String> FILES =
      List.of(
          "000-finance-write-support.xml",
          "001-finance-meter.xml",
          "002-finance-meter-assignment.xml",
          "003-finance-import.xml",
          "004-finance-reading.xml",
          "005-finance-tariff.xml",
          "006-finance-month-result.xml",
          "007-finance-invoice.xml",
          "008-finance-invoice-line.xml",
          "009-finance-adjustment.xml",
          "010-finance-ledger-outcome.xml",
          "011-finance-ledger-sign.xml",
          "012-finance-import-history.xml",
          "013-finance-request-completion.xml",
          "014-finance-import-acceptance.xml",
          "015-finance-balance-query-support.xml",
          "016-finance-evidence-history.xml",
          "017-finance-meter-register-limit.xml",
          "018-finance-financial-reference.xml");

  private FinanceSchemaFixtureSupport() {}

  static String database() throws Exception {
    String url = SharedPostgres.freshDatabase();
    migrate(url, "db/changelog/db.changelog-master.xml");
    for (String name : FILES) {
      String path = "db/changelog/finance/" + name;
      // RED starts with no Finance table. Tests assert the schema, not a missing-file exception.
      if (FinanceSchemaFixtureSupport.class.getClassLoader().getResource(path) != null)
        migrate(url, path);
    }
    return url;
  }

  static void migrate(String url, String path) throws Exception {
    try (Connection c = connect(url);
        var resources = new ClassLoaderResourceAccessor();
        var liquibase = new Liquibase(path, resources, new JdbcConnection(c))) {
      liquibase.update(new Contexts(), new LabelExpression());
    }
  }

  static Connection connect(String url) throws SQLException {
    return SharedPostgres.connect(url);
  }
}
