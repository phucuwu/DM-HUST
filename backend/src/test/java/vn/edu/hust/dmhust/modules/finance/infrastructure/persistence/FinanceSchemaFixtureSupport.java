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

/**
 * Real PostgreSQL Finance schemas. Since record 22 C-3 the production master includes {@code
 * finance/}, so {@link #database()} is the master alone; {@link #upgradeFrom(String)} rebuilds an
 * existing pre-Finance production database explicitly, for the upgrade tests.
 */
final class FinanceSchemaFixtureSupport {
  static final String MASTER = "db/changelog/db.changelog-master.xml";

  /** The production master before Finance was activated (test resource). */
  static final String PRE_FINANCE_MASTER = "db/changelog/pre-finance-master.xml";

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
          "018-finance-financial-reference.xml",
          "019-finance-hot-path-indexes.xml",
          "020-finance-billing-batch.xml",
          "021-finance-guard-read-indexes.xml",
          "022-finance-invoice-issued-indexes.xml",
          "023-finance-payment-receipt-action.xml",
          "024-finance-payment-claims.xml",
          "025-finance-receiving-instructions.xml",
          "026-finance-receiving-qr.xml",
          "027-finance-bank-receipt-verification.xml",
          "028-finance-posting-corrections.xml");

  private FinanceSchemaFixtureSupport() {}

  /** A fresh isolated database migrated by the production master, cloned from a cached template. */
  static String database() throws Exception {
    return SharedPostgres.migratedDatabase(MASTER);
  }

  /**
   * A fresh isolated database in an older state: the pre-Finance production master, then the
   * Finance changesets before {@code firstMissing}, cloned from a cached template. The caller
   * applies {@code firstMissing} as the upgrade.
   */
  static String upgradeFrom(String firstMissing) throws Exception {
    if (!FILES.contains(firstMissing))
      throw new IllegalArgumentException("Not a Finance changelog: " + firstMissing);
    return SharedPostgres.templateDatabase(
        "finance-upgrade:" + firstMissing,
        url -> {
          migrate(url, PRE_FINANCE_MASTER);
          for (String name : FILES) {
            if (name.equals(firstMissing)) break;
            migrate(url, "db/changelog/finance/" + name);
          }
        });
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
