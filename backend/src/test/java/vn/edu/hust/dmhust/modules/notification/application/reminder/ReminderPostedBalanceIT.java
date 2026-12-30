package vn.edu.hust.dmhust.modules.notification.application.reminder;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigInteger;
import java.sql.Connection;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Kind;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Posting;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PostedBalanceQueryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PostedBalanceReadRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PublicationWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.support.PaymentActionTestRows;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.notification.domain.ReminderOccurrence;
import vn.edu.hust.dmhust.modules.notification.infrastructure.persistence.adapter.NoticeWriteRepositoryAdapter;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * The cross-owner check of S2-F17 T131: {@link ManageReminderHandler} reads C's real {@code
 * PostedBalanceQuery} v1 ({@code PostedBalanceQueryAdapter}) over C's ledger on real PostgreSQL,
 * not the {@code FakePostedBalanceQuery} double of {@code ReminderIT}. The production master
 * changelog includes C's Finance changesets (record 22 C-3), so, like {@code
 * DebtReportPostedBalanceIT}, this applies the master alone to a fresh database and seeds synthetic
 * invoices and postings with C's own publication writer. The handler and its notice writer are
 * wired by hand.
 *
 * <p>A Pending payment claim cannot be modelled here: C's Finance changesets on main have no
 * payment-claim table and C exposes no claim writer, so a claim that is not yet confirmed or posted
 * is, on C's ledger, simply an invoice with no posted receipt. That case is the invoice with a
 * positive balance and no receipt in the AC-S2-F17-004-03 test below.
 *
 * <p>The dates are 2033-06-28 (Vietnam), which no other test uses. C allows one issued month result
 * per student and billing month, so each invoice of a student gets its own billing month.
 */
class ReminderPostedBalanceIT {

  /** The Vietnam date of the runs. */
  private static final LocalDate TODAY = LocalDate.of(2033, 6, 28);

  /** 08:00 Vietnam time on {@link #TODAY}. */
  private static final Instant NOW = Instant.parse("2033-06-28T01:00:00Z");

  private static final Instant ISSUED = Instant.parse("2033-05-20T03:00:00Z");

  /** The billing month of a student's first invoice; later ones take the months before it. */
  private static final YearMonth FIRST_MONTH = YearMonth.of(2033, 5);

  private static final long AMOUNT = 500_000;

  private JdbcTemplate jdbc;
  private TransactionTemplate tx;
  private PublicationWriteRepositoryAdapter publisher;
  private ManageReminderHandler reminders;
  private UUID room;
  private UUID roomType;
  private int invoices;

  @BeforeEach
  void freshFinanceDatabase() throws Exception {
    String url = SharedPostgres.freshDatabase();
    migrate(url, "db/changelog/db.changelog-master.xml");
    var ds =
        new DriverManagerDataSource(
            url, SharedPostgres.CONTAINER.getUsername(), SharedPostgres.CONTAINER.getPassword());
    jdbc = new JdbcTemplate(ds);
    var transactions = new DataSourceTransactionManager(ds);
    tx = new TransactionTemplate(transactions);
    var named = new NamedParameterJdbcTemplate(jdbc);
    publisher = new PublicationWriteRepositoryAdapter(named);
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    PostedBalanceQuery balances =
        new PostedBalanceQueryAdapter(new PostedBalanceReadRepositoryAdapter(named, clock));
    reminders =
        new ManageReminderHandler(
            balances, new NoticeWriteRepositoryAdapter(named), clock, transactions);
    var housing = new HousingFixtures(jdbc);
    var type = housing.roomType("Synthetic reminder", 1, 100, "ACTIVE", LocalDate.of(2032, 1, 1));
    roomType = type.id();
    room = housing.room(housing.building(1), "101", type, LocalDate.of(2032, 1, 1));
  }

  @Test
  @Tag("AC-S2-F17-004-01")
  @Tag("AC-S2-F17-004-02")
  void onlyThreeDaysBeforeAndTheFirstOverdueDayGetAReminderOnCsLedger() {
    UUID student = student();
    UUID inTwo = original(student, TODAY.plusDays(2), true);
    UUID inThree = original(student, TODAY.plusDays(3), true);
    UUID inFour = original(student, TODAY.plusDays(4), true);
    UUID oneAgo = original(student, TODAY.minusDays(1), true);
    UUID twoAgo = original(student, TODAY.minusDays(2), true);

    assertThat(reminders.remind(TODAY)).isEqualTo(2);

    assertThat(notices(inThree, ReminderOccurrence.BEFORE_DUE)).isEqualTo(1);
    assertThat(notices(oneAgo, ReminderOccurrence.FIRST_OVERDUE)).isEqualTo(1);
    for (UUID none : new UUID[] {inTwo, inFour, twoAgo}) {
      assertThat(notices(none, ReminderOccurrence.BEFORE_DUE)).isZero();
      assertThat(notices(none, ReminderOccurrence.FIRST_OVERDUE)).isZero();
    }
    assertThat(notices(inThree, ReminderOccurrence.FIRST_OVERDUE)).isZero();
    assertThat(notices(oneAgo, ReminderOccurrence.BEFORE_DUE)).isZero();
    assertThat(
            jdbc.queryForMap(
                "SELECT kind, record_type, record_ref, owning_team, source, recipient_account_id"
                    + " FROM notice WHERE source_event_id = ?",
                inThree + ":BEFORE_DUE"))
        .containsEntry("kind", "REMINDER_BEFORE_DUE")
        .containsEntry("record_type", "INVOICE")
        .containsEntry("record_ref", "INV-" + inThree)
        .containsEntry("owning_team", "FINANCE")
        .containsEntry("source", "REMINDER")
        .containsEntry("recipient_account_id", student);
    assertThat(
            jdbc.queryForObject(
                "SELECT kind FROM notice WHERE source_event_id = ?",
                String.class,
                oneAgo + ":FIRST_OVERDUE"))
        .isEqualTo("REMINDER_FIRST_OVERDUE");
    assertThat(noticesOf(student)).isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F17-004-03")
  void onlyAPositivePostedBalanceOnCsLedgerGetsAReminder() {
    UUID student = student();
    LocalDate due = TODAY.plusDays(3);
    UUID paid = original(student, due, true);
    post(paid, -AMOUNT, ISSUED.plusSeconds(3600));
    UUID credit = original(student, due, true);
    post(credit, -(AMOUNT + 100_000), ISSUED.plusSeconds(3600));
    // No posted receipt: what a Pending claim leaves on C's ledger. The balance stays positive.
    UUID unpaid = original(student, due, true);
    UUID partly = original(student, due, true);
    post(partly, -(AMOUNT - 1), ISSUED.plusSeconds(3600));
    // An invoice without lines is incomplete on C's side: no reminder on this run.
    UUID incomplete = original(student, due, false);

    assertThat(reminders.remind(TODAY)).isEqualTo(2);

    assertThat(notices(paid, ReminderOccurrence.BEFORE_DUE)).isZero();
    assertThat(notices(credit, ReminderOccurrence.BEFORE_DUE)).isZero();
    assertThat(notices(unpaid, ReminderOccurrence.BEFORE_DUE)).isEqualTo(1);
    assertThat(notices(partly, ReminderOccurrence.BEFORE_DUE)).isEqualTo(1);
    assertThat(notices(incomplete, ReminderOccurrence.BEFORE_DUE)).isZero();
    assertThat(noticesOf(student)).isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F17-004-04")
  void twoRunsOnCsLedgerGiveOneNoticePerOccurrence() {
    UUID student = student();
    UUID before = original(student, TODAY.plusDays(3), true);
    UUID overdue = original(student, TODAY.minusDays(1), true);

    assertThat(reminders.remind(TODAY)).isEqualTo(2);
    assertThat(reminders.remind(TODAY)).isZero();

    assertThat(notices(before, ReminderOccurrence.BEFORE_DUE)).isEqualTo(1);
    assertThat(notices(overdue, ReminderOccurrence.FIRST_OVERDUE)).isEqualTo(1);
    assertThat(deliveries(before, ReminderOccurrence.BEFORE_DUE)).isEqualTo(1);
    assertThat(deliveries(overdue, ReminderOccurrence.FIRST_OVERDUE)).isEqualTo(1);
    assertThat(noticesOf(student)).isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F17-004-03")
  void adjustedAndUnpostedAdjustmentInvoicesFollowPostedBalanceCompleteness() {
    UUID student = student();
    LocalDate due = TODAY.plusDays(3);
    UUID reducedToZero = original(student, due, true);
    adjustment(reducedToZero, -AMOUNT, ISSUED.plusSeconds(3600), true);
    UUID increased = original(student, due, true);
    post(increased, -AMOUNT, ISSUED.plusSeconds(1800));
    adjustment(increased, 50_000, ISSUED.plusSeconds(3600), true);
    UUID unposted = original(student, due, true);
    adjustment(unposted, 25_000, ISSUED.plusSeconds(3600), false);

    assertThat(reminders.remind(TODAY)).isEqualTo(1);

    assertThat(notices(reducedToZero, ReminderOccurrence.BEFORE_DUE)).isZero();
    assertThat(notices(increased, ReminderOccurrence.BEFORE_DUE)).isEqualTo(1);
    assertThat(notices(unposted, ReminderOccurrence.BEFORE_DUE)).isZero();
    assertThat(noticesOf(student)).isEqualTo(1);
  }

  private void adjustment(UUID invoice, long amount, Instant when, boolean publish) {
    tx.executeWithoutResult(s -> {
      UUID actor =
          jdbc.queryForObject(
              "SELECT r.student_account_id FROM finance_invoice i JOIN finance_month_result r ON r.id=i.month_result_id WHERE i.id=?",
              UUID.class,
              invoice);
      UUID evidence = UUID.randomUUID();
      UUID correction = UUID.randomUUID();
      UUID adjustment = UUID.randomUUID();
      jdbc.update(
          "INSERT INTO finance_evidence(id,kind,content,sha256,size_bytes,media_type,actor_id,created_at,retention_held) VALUES (?,'CORRECTION','synthetic'::bytea,encode(sha256('synthetic'::bytea),'hex'),9,'text/plain',?,?,false)",
          evidence,
          actor,
          Timestamp.from(when));
      jdbc.update(
          "INSERT INTO finance_source_correction(id,source_kind,source_id,previous_revision,corrected_revision,evidence_reference,reason,actor_id,recorded_at) VALUES (?,'READING',?,'1','2',?,'Synthetic adjustment',?,?)",
          correction,
          UUID.randomUUID(),
          evidence,
          actor,
          Timestamp.from(when));
      lock(actor, invoice);
      long ledgerRevision;
      Instant postedAt;
      if (publish) {
        var published =
            publisher.publish(
                List.of(
                    new Posting(
                        UUID.randomUUID(),
                        invoice,
                        Kind.ADJUSTMENT,
                        BigInteger.valueOf(amount),
                        adjustment,
                        actor)),
                List.of(),
                when);
        ledgerRevision = published.revision();
        postedAt = published.postedAt();
      } else {
        ledgerRevision =
            jdbc.queryForObject(
                "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class);
        postedAt = when;
      }
      jdbc.update(
          "INSERT INTO finance_adjustment(id,invoice_id,amount,reason,actor,posted_at,service_period,source_correction_identity,ledger_revision) VALUES (?,?,?,'Synthetic adjustment',?,?,'2033-05-01',?,?)",
          adjustment,
          invoice,
          amount,
          actor,
          Timestamp.from(postedAt),
          correction,
          ledgerRevision);
    });
  }

  private long notices(UUID invoice, ReminderOccurrence occurrence) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM notice WHERE source = 'REMINDER' AND source_event_id = ?",
        Long.class,
        occurrence.eventId(invoice.toString()));
  }

  private long deliveries(UUID invoice, ReminderOccurrence occurrence) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM notice_delivery d JOIN notice n ON n.id = d.notice_id"
            + " WHERE n.source_event_id = ?",
        Long.class,
        occurrence.eventId(invoice.toString()));
  }

  private long noticesOf(UUID student) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM notice WHERE recipient_account_id = ?", Long.class, student);
  }

  private UUID student() {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,password_hash,created_at,updated_at) VALUES (?,?,'STUDENT','synthetic',now(),now())",
        id,
        id + "@example.invalid");
    jdbc.update(
        "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at) VALUES (?,?,'Synthetic reminder','PENDING',now(),now(),now())",
        id,
        id.toString().replace("-", "").substring(0, 20));
    return id;
  }

  /**
   * An issued invoice with its ORIGINAL posting, as {@code DebtReportPostedBalanceIT} seeds one.
   */
  private UUID original(UUID student, LocalDate due, boolean line) {
    return tx.execute(s -> {
      long next =
          jdbc.queryForObject(
              "SELECT ledger_revision+1 FROM finance_publication_fence WHERE id=1", Long.class);
      UUID result = UUID.randomUUID();
      UUID revision = UUID.randomUUID();
      UUID invoice = UUID.randomUUID();
      LocalDate service = FIRST_MONTH.minusMonths(invoices++).atDay(1);
      jdbc.update(
          "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES (?,?,?,1,'ISSUED',?)",
          result,
          student,
          service,
          revision);
      jdbc.update(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,'ISSUED','{}','{}',?,?)",
          revision,
          result,
          Timestamp.from(ISSUED),
          student);
      jdbc.update(
          "INSERT INTO finance_invoice(id,month_result_id,reference,issued_at,due_date,original_total,basis_revision,issued_ledger_revision) VALUES (?,?,?,?,?,?,?,?)",
          invoice,
          result,
          "INV-" + invoice,
          Timestamp.from(ISSUED),
          due,
          AMOUNT,
          revision,
          next);
      if (line) {
        jdbc.update(
            "INSERT INTO finance_invoice_line(id,invoice_id,room_id,room_type_id,service_month,kind,nights,month_days,quantity,exact_basis,rounded_amount,rounding_rule_version,assignment_revision,rent_revision,basis_refs_json) VALUES (?,?,?,?,?,'RENT',1,?,1,'{}',?,'v1','synthetic-residency-revision','synthetic-rent-revision','{}')",
            UUID.randomUUID(),
            invoice,
            room,
            roomType,
            service,
            service.lengthOfMonth(),
            AMOUNT);
      }
      lock(student, invoice);
      publisher.publish(
          List.of(
              new Posting(
                  UUID.randomUUID(),
                  invoice,
                  Kind.ORIGINAL,
                  BigInteger.valueOf(AMOUNT),
                  invoice,
                  student)),
          List.of(),
          ISSUED);
      return invoice;
    });
  }

  /** A posted (confirmed) receipt of {@code -signedAmount} VND on the invoice. */
  private void post(UUID invoice, long signedAmount, Instant when) {
    tx.executeWithoutResult(s -> {
      UUID actor =
          jdbc.queryForObject(
              "SELECT r.student_account_id FROM finance_invoice i JOIN finance_month_result r ON r.id=i.month_result_id WHERE i.id=?",
              UUID.class,
              invoice);
      lock(actor, invoice);
      publisher.publish(
          List.of(
              new Posting(
                  UUID.randomUUID(),
                  invoice,
                  Kind.RECEIPT,
                  BigInteger.valueOf(signedAmount),
                  UUID.randomUUID(),
                  actor)),
          List.of(),
          when);
      PaymentActionTestRows.mirrorLedger(jdbc, invoice);
    });
  }

  private void lock(UUID actor, UUID invoice) {
    jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR KEY SHARE", actor);
    jdbc.queryForList("SELECT id FROM finance_invoice WHERE id=? FOR UPDATE", invoice);
  }

  private static void migrate(String url, String path) throws Exception {
    try (Connection c = SharedPostgres.connect(url);
        var resources = new ClassLoaderResourceAccessor();
        var liquibase = new Liquibase(path, resources, new JdbcConnection(c))) {
      liquibase.update(new Contexts(), new LabelExpression());
    }
  }
}
