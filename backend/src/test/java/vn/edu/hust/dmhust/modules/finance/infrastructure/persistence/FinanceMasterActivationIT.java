package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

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
