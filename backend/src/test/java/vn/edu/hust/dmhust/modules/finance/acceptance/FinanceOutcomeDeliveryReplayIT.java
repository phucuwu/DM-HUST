package vn.edu.hust.dmhust.modules.finance.acceptance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageAdjustmentHandler;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceFilter;
import vn.edu.hust.dmhust.modules.finance.contract.BalancePage;
import vn.edu.hust.dmhust.modules.finance.contract.FinancialOutcomeFeed;
import vn.edu.hust.dmhust.modules.finance.contract.OutcomeEvent;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.finance.contract.ReadinessEvent;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.finance.domain.SourceCorrection;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.BillingIssueWriteRepository;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.AdjustmentWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.BillingIssueWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.EvidenceWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.FinanceBillingGuardAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.FinanceReadinessChangeFeedAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.FinancialOutcomeFeedAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.InvoiceReadRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.InvoiceWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.OutcomeFeedReadRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PostedBalanceQueryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PostedBalanceReadRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PublicationWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.RequestWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.SourceCorrectionReadRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.SourceCorrectionWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.notification.application.notice.ManageNoticeHandler;
import vn.edu.hust.dmhust.modules.notification.contract.AccommodationOutcomeFeed;
import vn.edu.hust.dmhust.modules.notification.contract.ApplicationOutcomeFeed;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.modules.notification.domain.repository.write.NoticeWriteRepository;
import vn.edu.hust.dmhust.modules.notification.infrastructure.persistence.adapter.NoticeReadRepositoryAdapter;
import vn.edu.hust.dmhust.modules.notification.infrastructure.persistence.adapter.NoticeWriteRepositoryAdapter;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * S2-F15 T130/T134 targeted evidence for the C side of outcome delivery (AC-S2-F15-010-02,
 * AC-S2-F15-006-06). C's real issuance writer and adjustment command publish; A's real notice
 * consumer reads C's real {@code FinancialOutcomeFeed}. A's own notice behaviour is proven in
 * {@code FinanceNoticeCreationIT}; what that test does not cover, and this one does, is that:
 *
 * <ul>
 *   <li>outcomes of a real issuance/adjustment keep the same event IDs, positions and order on
 *       every re-read, so a consumer can deduplicate;
 *   <li>a NO_CHARGE result and every readiness change publish no student invoice notice;
 *   <li>a failed, repeated or read-marked delivery leaves C's postings, outcomes, fence and posted
 *       balances byte-for-byte unchanged, and an adjustment replay publishes nothing new.
 * </ul>
 *
 * Real F16 receipt outcomes and a production billing batch are not exercised: their producers are
 * not delivered.
 */
class FinanceOutcomeDeliveryReplayIT {
  private static final Instant AT = Instant.parse("2026-12-01T00:00:00Z");
  private static final LocalDate MONTH = LocalDate.of(2026, 11, 1);
  private static final LocalDate DUE = LocalDate.of(2026, 12, 15);
  private static final List<String> C_TABLES =
      List.of(
          "finance_publication_fence",
          "finance_ledger_event",
          "finance_outcome",
          "finance_invoice",
          "finance_invoice_line",
          "finance_adjustment",
          "finance_month_result",
          "finance_month_result_revision");

  @Test
  @Tag("AC-S2-F15-010-02")
  @Tag("AC-S2-F15-006-06")
  @Tag("BR-S2-NOT-01")
  void failedRepeatedAndReadDeliveriesLeaveIssuanceAdjustmentAndBalancesIntact() throws Exception {
    String url = SharedPostgres.freshDatabase();
    try (Connection c = SharedPostgres.connect(url);
        var resources = new ClassLoaderResourceAccessor();
        var liquibase =
            new Liquibase(
                "db/changelog/db.changelog-master.xml", resources, new JdbcConnection(c))) {
      liquibase.update(new Contexts(), new LabelExpression());
    }
    var ds =
        new DriverManagerDataSource(
            url, SharedPostgres.CONTAINER.getUsername(), SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var named = new NamedParameterJdbcTemplate(ds);
    var manager = new DataSourceTransactionManager(ds);
    var tx = new TransactionTemplate(manager);
    var publication = new PublicationWriteRepositoryAdapter(named);

    UUID actor = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic Finance','no-login',now(),now())",
        actor,
        actor + "@example.invalid");
    var housing = new HousingFixtures(jdbc);
    var type = housing.roomType(1, LocalDate.of(2026, 1, 1));
    UUID room = housing.room(housing.building(1), "101", type, LocalDate.of(2026, 1, 1));
    UUID[] charged = preview(jdbc, tx, actor);
    UUID[] free = preview(jdbc, tx, actor);

    // C issues one positive invoice and one complete NO_CHARGE result in one publication.
    UUID invoice = UUID.randomUUID();
    var record =
        new BillingIssueRecord(
            invoice,
            charged[0],
            charged[1],
            charged[2],
            MONTH,
            DUE,
            BigInteger.valueOf(100),
            List.of(
                new BillingIssueRecord.Line(
                    UUID.randomUUID(),
                    room,
                    type.id(),
                    MONTH,
                    BillingIssueRecord.Kind.RENT,
                    1,
                    30,
                    BigDecimal.ONE,
                    "{\"numerator\":100}",
                    BigInteger.valueOf(100),
                    "F15-VND-HALF-UP-LARGEST-REMAINDER-v1",
                    "synthetic-assignment-revision",
                    "{\"source\":\"synthetic\"}",
                    "synthetic-rent-revision",
                    null,
                    null)));
    var zero = new BillingIssueWriteRepository.ZeroResult(free[0], free[1], free[2], MONTH);
    tx.executeWithoutResult(s -> {
      jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR KEY SHARE", actor);
      new FinanceBillingGuardAdapter(named).lock(Set.of(charged[2], free[2]));
      new BillingIssueWriteRepositoryAdapter(named, publication)
          .issue(List.of(record), List.of(zero), actor, AT);
    });

    // C adjusts it through its real command, then replays the same request.
    UUID evidence = UUID.randomUUID(), origin = UUID.randomUUID();
    tx.executeWithoutResult(s -> {
      new EvidenceWriteRepositoryAdapter(named)
          .store(
              FinanceEvidence.create(
                  evidence,
                  FinanceEvidence.Kind.CORRECTION,
                  "text/plain",
                  "Synthetic retained correction".getBytes(StandardCharsets.UTF_8),
                  actor,
                  AT.plusSeconds(1)));
      new SourceCorrectionWriteRepositoryAdapter(named)
          .insert(
              new SourceCorrection(
                  origin,
                  "TARIFF",
                  UUID.randomUUID(),
                  "1",
                  "2",
                  evidence,
                  "Synthetic source correction",
                  actor,
                  AT.plusSeconds(2)));
    });
    var json = JsonMapper.builder().build();
    var balanceReads =
        new PostedBalanceReadRepositoryAdapter(
            named, Clock.fixed(AT.plusSeconds(60), ZoneOffset.UTC));
    var adjustments =
        new ManageAdjustmentHandler(
            manager,
            Clock.fixed(AT.plusSeconds(30), ZoneOffset.UTC),
            new RequestWriteRepositoryAdapter(named, json),
            new SourceCorrectionReadRepositoryAdapter(named),
            new InvoiceReadRepositoryAdapter(named),
            new FinanceBillingGuardAdapter(named),
            new InvoiceWriteRepositoryAdapter(named),
            balanceReads,
            publication,
            new AdjustmentWriteRepositoryAdapter(named),
            json,
            entry -> {});
    UUID request = UUID.randomUUID();
    var adjusted =
        tx.execute(s ->
            adjustments.adjust(
                actor, request, invoice, origin, BigInteger.valueOf(80), "Correct charges"));
    String afterAdjust = cState(jdbc);
    var replayed =
        tx.execute(s ->
            adjustments.adjust(
                actor, request, invoice, origin, BigInteger.valueOf(80), "Correct charges"));
    assertThat(replayed).isEqualTo(adjusted);
    assertThat(cState(jdbc))
        .as("an adjustment replay publishes nothing new")
        .isEqualTo(afterAdjust);

    // The notice feed: stable IDs/positions/order on re-read; no NO_CHARGE or readiness notice.
    FinancialOutcomeFeed feed =
        new FinancialOutcomeFeedAdapter(new OutcomeFeedReadRepositoryAdapter(named));
    List<OutcomeEvent> first = feed.readAfter(0, 200).events();
    List<OutcomeEvent> again = feed.readAfter(0, 200).events();
    assertThat(again).isEqualTo(first);
    UUID adjustment = adjusted.adjustments().getFirst().id();
    assertThat(first)
        .extracting(
            OutcomeEvent::kind,
            OutcomeEvent::studentAccountId,
            OutcomeEvent::recordType,
            OutcomeEvent::recordRef)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(
                "INVOICE_ISSUED", charged[2], "INVOICE", invoice.toString()),
            org.assertj.core.groups.Tuple.tuple(
                "CHARGE_ADJUSTED", charged[2], "ADJUSTMENT", adjustment.toString()));
    assertThat(first).extracting(OutcomeEvent::position).isSorted().doesNotHaveDuplicates();
    assertThat(feed.readAfter(first.getFirst().position(), 200).events())
        .containsExactly(first.get(1));
    assertThat(first).noneMatch(e -> e.studentAccountId().equals(free[2]));
    List<ReadinessEvent> readiness =
        new FinanceReadinessChangeFeedAdapter(new OutcomeFeedReadRepositoryAdapter(named))
            .readAfter(0, 100)
            .events();
    assertThat(readiness)
        .extracting(ReadinessEvent::studentAccountId)
        .contains(charged[2], free[2]);

    PostedBalanceQuery balances = new PostedBalanceQueryAdapter(balanceReads);
    var reference = balances.captureReadReference(AT.plusSeconds(60));
    BalancePage balanceBefore =
        balances.readAt(reference, BalanceFilter.all(), Optional.empty(), 100);
    assertThat(balanceBefore.rows())
        .singleElement()
        .satisfies(r -> assertThat(r.positiveOutstanding()).isEqualTo(BigInteger.valueOf(80)));
    String before = cState(jdbc);

    // A's delivery fails after its notices were written: A rolls back; C is untouched.
    var realNotices = new NoticeWriteRepositoryAdapter(named);
    NoticeWriteRepository failing =
        (NoticeWriteRepository)
            Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[] {NoticeWriteRepository.class},
                (proxy, method, args) -> {
                  if (method.getName().equals("createDeliveries"))
                    throw new IllegalStateException("Synthetic email delivery store failure");
                  try {
                    return method.invoke(realNotices, args);
                  } catch (InvocationTargetException e) {
                    throw e.getCause();
                  }
                });
    assertThatIllegalStateException()
        .isThrownBy(() -> consumer(failing, named, feed, manager).poll(NoticeSource.FINANCE, 200));
    assertThat(jdbc.queryForObject("SELECT count(*) FROM notice", Long.class)).isZero();
    assertThat(cState(jdbc)).isEqualTo(before);

    // Retry: one notice per outcome, keyed by C's stable event ID.
    var notices = consumer(realNotices, named, feed, manager);
    assertThat(notices.poll(NoticeSource.FINANCE, 200)).isEqualTo(2);
    assertThat(notices.poll(NoticeSource.FINANCE, 200)).isZero();
    long noticeCount = jdbc.queryForObject("SELECT count(*) FROM notice", Long.class);
    long deliveryCount = jdbc.queryForObject("SELECT count(*) FROM notice_delivery", Long.class);
    assertThat(noticeCount).isEqualTo(2);
    assertThat(deliveryCount).isPositive();

    // Duplicate delivery: rewind A's consumer position so C's same two events are delivered
    // again. A re-reads both events but creates no second notice or delivery.
    jdbc.update(
        "UPDATE notification_feed_position SET last_position = 0 WHERE source = ?",
        NoticeSource.FINANCE.name());
    assertThat(notices.poll(NoticeSource.FINANCE, 200))
        .as("both events are redelivered to A")
        .isEqualTo(2);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM notice", Long.class))
        .as("a redelivered event creates no second notice")
        .isEqualTo(noticeCount);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM notice_delivery", Long.class))
        .as("a redelivered event creates no second delivery")
        .isEqualTo(deliveryCount);
    assertThat(cState(jdbc)).isEqualTo(before);
    Map<String, String> byEvent = new LinkedHashMap<>();
    jdbc.queryForList(
            "SELECT source_event_id, kind FROM notice WHERE recipient_account_id=? ORDER BY outcome_recorded_at, kind DESC",
            charged[2])
        .forEach(r -> byEvent.put((String) r.get("source_event_id"), (String) r.get("kind")));
    Map<String, String> expected = new LinkedHashMap<>();
    first.forEach(e -> expected.put(e.eventId(), e.kind()));
    assertThat(byEvent).containsExactlyInAnyOrderEntriesOf(expected);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM notice WHERE recipient_account_id=?", Long.class, free[2]))
        .as("NO_CHARGE and readiness changes give the student no invoice notice")
        .isZero();

    // Read state in A changes nothing in C.
    UUID noticeId =
        jdbc.queryForObject(
            "SELECT id FROM notice WHERE recipient_account_id=? AND kind='INVOICE_ISSUED'",
            UUID.class,
            charged[2]);
    tx.executeWithoutResult(
        s -> assertThat(realNotices.markRead(noticeId, charged[2], AT.plusSeconds(90))).isTrue());
    assertThat(cState(jdbc)).isEqualTo(before);
    assertThat(balances.readAt(reference, BalanceFilter.all(), Optional.empty(), 100))
        .isEqualTo(balanceBefore);
    assertThat(feed.readAfter(0, 200).events()).isEqualTo(first);
  }

  private static ManageNoticeHandler consumer(
      NoticeWriteRepository writes,
      NamedParameterJdbcTemplate named,
      FinancialOutcomeFeed feed,
      DataSourceTransactionManager manager) {
    var beans = new StaticListableBeanFactory(Map.of("financialOutcomeFeed", feed));
    return new ManageNoticeHandler(
        writes,
        new NoticeReadRepositoryAdapter(named),
        beans.getBeanProvider(ApplicationOutcomeFeed.class),
        beans.getBeanProvider(AccommodationOutcomeFeed.class),
        beans.getBeanProvider(FinancialOutcomeFeed.class),
        null,
        null,
        Clock.fixed(AT.plusSeconds(60), ZoneOffset.UTC),
        manager);
  }

  /** A digest of every C-owned row that carries postings, outcomes or balances. */
  private static String cState(JdbcTemplate jdbc) {
    var digest = new StringBuilder();
    for (String table : C_TABLES)
      digest
          .append(table)
          .append('=')
          .append(
              jdbc.queryForObject(
                  "SELECT count(*) || ':' || coalesce(md5(string_agg(t::text, '|' ORDER BY t::text)), '') FROM "
                      + table
                      + " t",
                  String.class))
          .append(';');
    return digest.toString();
  }

  /** A PREVIEW result ready for issue: {result id, basis revision id, student}. */
  private static UUID[] preview(JdbcTemplate jdbc, TransactionTemplate tx, UUID actor) {
    UUID student = UUID.randomUUID(), id = UUID.randomUUID(), basis = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,password_hash,created_at,updated_at) VALUES (?,?,'STUDENT','synthetic',now(),now())",
        student,
        student + "@example.invalid");
    jdbc.update(
        "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at) VALUES (?,?,'Synthetic delivery','PENDING',now(),now(),now())",
        student,
        student.toString().replace("-", "").substring(0, 20));
    tx.executeWithoutResult(s -> {
      jdbc.update(
          "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES (?,?,?,1,'PREVIEW',?)",
          id,
          student,
          MONTH,
          basis);
      jdbc.update(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,'PREVIEW','{\"v\":1}','{\"complete\":true}',?,?)",
          basis,
          id,
          Timestamp.from(AT.minusSeconds(60)),
          actor);
    });
    return new UUID[] {id, basis, student};
  }
}
