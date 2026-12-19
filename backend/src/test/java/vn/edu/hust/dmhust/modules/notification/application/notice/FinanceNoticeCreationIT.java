package vn.edu.hust.dmhust.modules.notification.application.notice;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.contract.FinancialOutcomeFeed;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Outcome;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Published;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Stream;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.FinancialOutcomeFeedAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.OutcomeFeedReadRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PublicationWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.notification.contract.AccommodationOutcomeFeed;
import vn.edu.hust.dmhust.modules.notification.contract.ApplicationOutcomeFeed;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.modules.notification.infrastructure.persistence.adapter.NoticeReadRepositoryAdapter;
import vn.edu.hust.dmhust.modules.notification.infrastructure.persistence.adapter.NoticeWriteRepositoryAdapter;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * S2-F17 T024: notices from C's financial outcomes, with no double. The outcomes are written by C's
 * own publication writer and read through C's {@code FinancialOutcomeFeedAdapter}, so the
 * cross-owner check of contract {@code FinancialOutcomeFeed} v1 runs against real PostgreSQL.
 *
 * <p>C's {@code finance/} changesets are not in the production master changelog yet (S2-F15 T027),
 * so the Spring test database has no finance table. This test builds a fresh database from the
 * master plus C's changesets, as C's own schema tests do, and wires the poll by hand. Only the kind
 * of each outcome is chosen here; C's commands that pick it are not driven. Recipients are
 * synthetic accounts.
 */
class FinanceNoticeCreationIT {

  /** C's changesets, in C's dependency order (as its FinanceSchemaFixtureSupport applies them). */
  private static final List<String> FINANCE_CHANGESETS =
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
          "017-finance-meter-register-limit.xml");

  private static final List<String> FINANCE_KINDS =
      List.of(
          "INVOICE_ISSUED",
          "CHARGE_ADJUSTED",
          "PAYMENT_CLAIM_CONFIRMED",
          "PAYMENT_CLAIM_REJECTED",
          "PAYMENT_POSTING_CORRECTED");

  private static JdbcTemplate jdbc;
  private static TransactionTemplate transaction;
  private static PublicationWriteRepository publication;
  private static ManageNoticeHandler notices;

  @BeforeAll
  static void database() throws Exception {
    String url = SharedPostgres.freshDatabase();
    migrate(url, "db/changelog/db.changelog-master.xml");
    for (String name : FINANCE_CHANGESETS) {
      migrate(url, "db/changelog/finance/" + name);
    }
    var source =
        new DriverManagerDataSource(
            url, SharedPostgres.CONTAINER.getUsername(), SharedPostgres.CONTAINER.getPassword());
    jdbc = new JdbcTemplate(source);
    var named = new NamedParameterJdbcTemplate(jdbc);
    var transactions = new DataSourceTransactionManager(source);
    transaction = new TransactionTemplate(transactions);
    publication = new PublicationWriteRepositoryAdapter(named);
    FinancialOutcomeFeed feed =
        new FinancialOutcomeFeedAdapter(new OutcomeFeedReadRepositoryAdapter(named));
    var beans = new StaticListableBeanFactory(Map.of("financialOutcomeFeed", feed));
    notices =
        new ManageNoticeHandler(
            new NoticeWriteRepositoryAdapter(named),
            new NoticeReadRepositoryAdapter(named),
            beans.getBeanProvider(ApplicationOutcomeFeed.class),
            beans.getBeanProvider(AccommodationOutcomeFeed.class),
            beans.getBeanProvider(FinancialOutcomeFeed.class),
            null,
            null,
            Clock.systemUTC(),
            transactions);
  }

  @Test
  @Tag("AC-S2-F17-001-01")
  void everyFinanceKindGivesOneNoticeForItsOwnerOnly() {
    UUID owner = account();
    UUID other = account();
    for (String kind : FINANCE_KINDS) {
      publish(owner, kind, Stream.NOTICE, null);
    }
    publish(owner, "INVOICE_VOIDED", Stream.NOTICE, null);
    publish(owner, "FINANCIAL_READINESS_CHANGED", Stream.READINESS, null);
    publish(owner, "INVOICE_ISSUED", Stream.INTERNAL, null);

    pollFinance();
    pollFinance();

    assertThat(noticesOf(owner)).isEqualTo(FINANCE_KINDS.size());
    assertThat(noticesOf(other)).isZero();
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT kind, source, owning_team, record_type FROM notice"
                + " WHERE recipient_account_id = ?",
            owner);
    assertThat(rows)
        .extracting(row -> row.get("kind"))
        .containsExactlyInAnyOrderElementsOf(FINANCE_KINDS);
    assertThat(rows)
        .allSatisfy(row -> {
          assertThat(row.get("source")).isEqualTo(NoticeSource.FINANCE.name());
          assertThat(row.get("owning_team")).isEqualTo("FINANCE");
          assertThat(row.get("record_type")).isEqualTo("INVOICE");
        });
  }

  @Test
  @Tag("AC-S2-F17-001-03")
  void aFinanceNoticeKeepsThePostingTimeOfItsOutcome() {
    UUID owner = account();
    Published published = publish(owner, "INVOICE_ISSUED", Stream.NOTICE, null);

    pollFinance();

    Map<String, Object> row =
        jdbc.queryForMap(
            "SELECT outcome_recorded_at, created_at FROM notice WHERE recipient_account_id = ?",
            owner);
    Instant recorded = ((Timestamp) row.get("outcome_recorded_at")).toInstant();
    assertThat(recorded).isEqualTo(published.postedAt());
    assertThat(recorded).isBeforeOrEqualTo(((Timestamp) row.get("created_at")).toInstant());
  }

  @Test
  @Tag("AC-S2-F17-001-04")
  void aCorrectedFinancePostingIsANewNoticeAndTheEarlierOneStays() {
    UUID owner = account();
    UUID first = UUID.randomUUID();
    publishEvent(first, owner, "PAYMENT_CLAIM_CONFIRMED", Stream.NOTICE, null);
    pollFinance();
    UUID correction = UUID.randomUUID();
    publishEvent(correction, owner, "PAYMENT_POSTING_CORRECTED", Stream.NOTICE, first);

    pollFinance();

    assertThat(noticesOf(owner)).isEqualTo(2);
    assertThat(
            jdbc.queryForObject(
                "SELECT corrects_event_id FROM notice WHERE source_event_id = ?",
                String.class,
                correction.toString()))
        .isEqualTo(first.toString());
  }

  private static void pollFinance() {
    while (notices.poll(NoticeSource.FINANCE, ManageNoticeHandler.BATCH)
        == ManageNoticeHandler.BATCH) {
      // keep reading
    }
  }

  private static long noticesOf(UUID student) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM notice WHERE recipient_account_id = ?", Long.class, student);
  }

  private static Published publish(UUID owner, String kind, Stream stream, UUID corrects) {
    return publishEvent(UUID.randomUUID(), owner, kind, stream, corrects);
  }

  /** One outcome through C's publication writer, in a read-write transaction as C requires. */
  private static Published publishEvent(
      UUID eventId, UUID owner, String kind, Stream stream, UUID corrects) {
    UUID source = UUID.randomUUID();
    Outcome outcome =
        new Outcome(
            eventId,
            source,
            "1",
            owner,
            owner,
            "STUDENT",
            kind,
            stream,
            corrects,
            "INVOICE",
            source.toString());
    return transaction.execute(
        status -> publication.publish(List.of(), List.of(outcome), Instant.now()));
  }

  /** A synthetic student account; C's outcome has a foreign key to {@code user_account}. */
  private static UUID account() {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id, login_email, classification, password_hash, created_at,"
            + " updated_at) VALUES (?, ?, 'STUDENT', 'synthetic', now(), now())",
        id,
        id + "@example.invalid");
    return id;
  }

  private static void migrate(String url, String changelog) throws Exception {
    try (Connection connection = SharedPostgres.connect(url);
        var resources = new ClassLoaderResourceAccessor();
        var liquibase = new Liquibase(changelog, resources, new JdbcConnection(connection))) {
      liquibase.update(new Contexts(), new LabelExpression());
    }
  }
}
