package vn.edu.hust.dmhust.modules.finance.acceptance;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.application.payment.ManagePaymentActionHandler;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PostedBalanceReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.*;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPostingCommand.Action;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPostingCommand.TrustedActor;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Kind;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Posting;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.EvidenceWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.support.*;

/**
 * Joint tests of the minimal F16 part (record 31) with C's {@code ReceiptPosting} against
 * PostgreSQL (receipt-posting-handoff-v1 §5): real receipt and action rows, the real {@code
 * ReceiptLock} with its revision recheck, the FC-2 parent locks, and the P-6 two-way check between
 * the ledger's RECEIPT/REVERSAL rows and the action rows.
 */
@SpringBootTest(
    properties = {"spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml"})
@ActiveProfiles("test")
@Import(MutableClockConfig.class)
class PaymentActionPostingIT {
  private static final String URL =
      SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml");
  private static final LocalDate DECEMBER = LocalDate.of(2026, 12, 1);

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry r) {
    r.add("DB_URL", () -> URL);
    r.add("DB_USERNAME", SharedPostgres.CONTAINER::getUsername);
    r.add("DB_PASSWORD", SharedPostgres.CONTAINER::getPassword);
  }

  @Autowired JdbcTemplate jdbc;
  @Autowired TransactionTemplate tx;
  @Autowired MutableClock clock;
  @Autowired ManagePaymentActionHandler actions;
  @Autowired FinanceBillingGuard guards;
  @Autowired InvoiceWriteRepository invoiceLocks;
  @Autowired BillingIssueWriteRepository issues;
  @Autowired PublicationWriteRepository publication;
  @Autowired PostedBalanceReadRepository balances;

  private UUID actor;
  private Instant base;

  @BeforeEach
  void setup() {
    var previous =
        jdbc.queryForObject(
            "SELECT last_posted_at FROM finance_publication_fence WHERE id=1", Timestamp.class);
    base =
        previous == null
            ? Instant.parse("2027-01-01T00:00:00Z")
            : previous.toInstant().plusSeconds(1000);
    clock.set(base.plusSeconds(60));
    actor = account("STAFF");
  }

  // ---- effects with real records -----------------------------------------------------------

  @Test
  @Tag("AC-S2-F15-008-01")
  @Tag("AC-S2-F15-008-03")
  void confirmReverseAndMoveRecordOneActionEachAndOldReferencesReproduceOldBalances() {
    var a = issued(student(), 600);
    var b = issued(student(), 700);
    var receipt = receipt(a.student(), 1_000);

    var before = capture();
    var confirm = confirm(receipt, a.invoice(), 600, "0");
    var confirmed = actions.post(confirm);
    tick();
    var reverse = reverse(receipt, confirm.actionId(), a.invoice(), 200, "1");
    var reversed = actions.post(reverse);
    tick();
    var move = move(receipt, confirm.actionId(), a.invoice(), b.invoice(), 300, "2");
    var moved = actions.post(move);

    assertThat(action(confirm.actionId()))
        .isEqualTo(new ActionRow(receipt, "CONFIRM", null, a.invoice(), 600, null, "0", confirmed));
    assertThat(action(reverse.actionId()))
        .isEqualTo(
            new ActionRow(
                receipt, "REVERSE", a.invoice(), null, 200, confirm.actionId(), "1", reversed));
    assertThat(action(move.actionId()))
        .isEqualTo(
            new ActionRow(
                receipt, "MOVE", a.invoice(), b.invoice(), 300, confirm.actionId(), "2", moved));
    assertThat(ledgerKinds(move.actionId())).containsExactly("REVERSAL", "RECEIPT");

    // Every cut is complete (the two-way check holds) and keeps the balance it had then.
    assertThat(outstanding(a, before)).isEqualTo(600);
    assertThat(outstanding(a, confirmed.reference())).isEqualTo(0);
    assertThat(outstanding(a, reversed.reference())).isEqualTo(200);
    assertThat(outstanding(a, moved.reference())).isEqualTo(500);
    assertThat(outstanding(b, reversed.reference())).isEqualTo(700);
    assertThat(outstanding(b, moved.reference())).isEqualTo(400);
  }

  // ---- replay and conflicts ----------------------------------------------------------------

  @Test
  @Tag("AC-S2-F15-008-01")
  void aReplayReturnsTheOriginalResultWithoutASecondActionAndAChangedPayloadConflicts() {
    var a = issued(student(), 600);
    var receipt = receipt(a.student(), 600);
    var command = confirm(receipt, a.invoice(), 400, "0");
    var original = actions.post(command);

    // The receipt revision moved on, but a replay never rechecks it: same result, no new row.
    tick();
    assertThat(actions.post(command)).isEqualTo(original);
    assertThat(actions.post(reauthorized(command))).isEqualTo(original);
    assertThat(
            count(
                "SELECT count(*) FROM finance_payment_posting_action WHERE receipt_id=?", receipt))
        .isEqualTo(1);
    assertThat(
            count(
                "SELECT count(*) FROM finance_ledger_event WHERE source_id=?", command.actionId()))
        .isEqualTo(1);

    refused(withAmount(command, 401), "IDEMPOTENCY_CONFLICT");
    assertThat(
            count(
                "SELECT count(*) FROM finance_payment_posting_action WHERE receipt_id=?", receipt))
        .isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F15-008-01")
  void aStaleRevisionAnUnknownReceiptOrAConfirmationBeyondTheReceiptIsRefusedWithNoRows() {
    var a = issued(student(), 900);
    var receipt = receipt(a.student(), 500);
    actions.post(confirm(receipt, a.invoice(), 300, "0"));

    refused(confirm(receipt, a.invoice(), 100, "0"), ManagePaymentActionHandler.STALE_REVISION);
    refused(confirm(receipt, a.invoice(), 201, "1"), ManagePaymentActionHandler.CONFLICT);
    refused(confirm(UUID.randomUUID(), a.invoice(), 1, "0"), ManagePaymentActionHandler.CONFLICT);

    var rest = actions.post(confirm(receipt, a.invoice(), 200, "1"));
    assertThat(outstanding(a, rest.reference())).isEqualTo(400);
  }

  @Test
  @Tag("AC-S2-F15-008-01")
  void overReversalAndAWrongInvoiceMoveAreRefusedWithNoRows() {
    var a = issued(student(), 600);
    var b = issued(student(), 600);
    var receipt = receipt(a.student(), 600);
    var confirm = confirm(receipt, a.invoice(), 600, "0");
    actions.post(confirm);
    actions.post(reverse(receipt, confirm.actionId(), a.invoice(), 400, "1"));

    refused(
        reverse(receipt, confirm.actionId(), a.invoice(), 201, "2"), "RECEIPT_POSTING_CONFLICT");
    // The corrected action's receipt is on a, not b: moving from b is a wrong source invoice.
    refused(
        move(receipt, confirm.actionId(), b.invoice(), a.invoice(), 1, "2"),
        "RECEIPT_POSTING_CONFLICT");
    // Unknown target invoice.
    refused(
        move(receipt, confirm.actionId(), a.invoice(), UUID.randomUUID(), 1, "2"),
        "RECEIPT_POSTING_CONFLICT");
    assertThat(
            count(
                "SELECT count(*) FROM finance_payment_posting_action WHERE receipt_id=?", receipt))
        .isEqualTo(2);
  }

  // ---- transaction participation -----------------------------------------------------------

  @Test
  @Tag("AC-S2-F15-008-01")
  void aRollbackAfterPublishLeavesLedgerOutcomesCountersRequestsAndActionsUnchanged() {
    var a = issued(student(), 600);
    var receipt = receipt(a.student(), 600);
    var command = confirm(receipt, a.invoice(), 600, "0");
    var fence = fence();
    var outcomes = count("SELECT count(*) FROM finance_outcome");

    tx.executeWithoutResult(s -> {
      var result = actions.post(command);
      assertThat(result.ledgerRevision()).isEqualTo((Long) fence.get("ledger_revision") + 1);
      assertThat(
              count(
                  "SELECT count(*) FROM finance_payment_posting_action WHERE id=?",
                  command.actionId()))
          .isEqualTo(1);
      s.setRollbackOnly();
    });

    assertThat(fence()).isEqualTo(fence);
    assertThat(count("SELECT count(*) FROM finance_outcome")).isEqualTo(outcomes);
    assertThat(
            count(
                "SELECT count(*) FROM finance_ledger_event WHERE source_id=?", command.actionId()))
        .isZero();
    assertThat(count("SELECT count(*) FROM finance_request WHERE request_id=?", command.actionId()))
        .isZero();
    assertThat(
            count(
                "SELECT count(*) FROM finance_payment_posting_action WHERE receipt_id=?", receipt))
        .isZero();

    // The same command, retried with the same revision, now commits once.
    actions.post(command);
    assertThat(
            count(
                "SELECT count(*) FROM finance_payment_posting_action WHERE receipt_id=?", receipt))
        .isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F15-008-01")
  void theStudentParentIsLockedBeforeAnyFinanceTier() throws Exception {
    var a = issued(student(), 600);
    var receipt = receipt(a.student(), 600);
    var held = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(3)) {
      var holder =
          pool.submit(() ->
              tx.executeWithoutResult(s -> {
                jdbc.queryForList(
                    "SELECT 1 FROM student WHERE account_id=? FOR UPDATE", a.student());
                held.countDown();
                await(release);
              }));
      assertThat(held.await(10, TimeUnit.SECONDS)).isTrue();
      var poster = pool.submit(() -> actions.post(confirm(receipt, a.invoice(), 600, "0")));
      waitUntilBlocked();
      assertThat(poster.isDone()).isFalse();
      // Blocked at the student tier: the guard, invoice and fence are all still free.
      assertThat(probe(pool, "finance_student_guard", "student_account_id", a.student()))
          .isEqualTo("free");
      assertThat(probe(pool, "finance_invoice", "id", a.invoice())).isEqualTo("free");
      assertThat(probe(pool, "finance_publication_fence", "id", 1)).isEqualTo("free");
      release.countDown();
      holder.get(10, TimeUnit.SECONDS);
      assertThat(poster.get(10, TimeUnit.SECONDS).affectedInvoiceIds())
          .containsExactly(a.invoice());
    }
  }

  @Test
  @Tag("AC-S2-F15-008-01")
  @Tag("AC-S2-F15-008-03")
  void aReceiptRacingAnAdjustmentSerializesOnTheInvoiceAndEveryCutStaysReconciled()
      throws Exception {
    var a = issued(student(), 600);
    var receipt = receipt(a.student(), 600);
    var held = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      var adjusting =
          pool.submit(() ->
              tx.execute(s -> {
                var published = adjustment(a, 100);
                held.countDown();
                await(release);
                return published;
              }));
      assertThat(held.await(10, TimeUnit.SECONDS)).isTrue();
      var poster = pool.submit(() -> actions.post(confirm(receipt, a.invoice(), 600, "0")));
      waitUntilBlocked();
      assertThat(poster.isDone()).isFalse();
      // A reference captured now includes neither uncommitted effect.
      var pinned = capture();
      release.countDown();
      var adjusted = adjusting.get(10, TimeUnit.SECONDS);
      var posted = poster.get(10, TimeUnit.SECONDS);

      assertThat(posted.ledgerRevision()).isEqualTo(adjusted.revision() + 1);
      assertThat(outstanding(a, pinned)).isEqualTo(600);
      assertThat(outstanding(a, new BalanceReference(adjusted.postedAt(), adjusted.revision())))
          .isEqualTo(700);
      assertThat(outstanding(a, posted.reference())).isEqualTo(100);
      assertThat(outstanding(a, pinned)).isEqualTo(600);
    }
  }

  // ---- P-6 two-way check -------------------------------------------------------------------

  @Test
  @Tag("AC-S2-F15-008-03")
  void aReceiptLedgerRowWithoutItsActionMakesTheInvoiceInconsistentFromItsCutOn() {
    var a = issued(student(), 600);
    var before = capture();
    var orphan = ledger(a, Kind.RECEIPT, -100, UUID.randomUUID());

    assertThat(reasons(a, before)).isEmpty();
    assertThat(reasons(a, new BalanceReference(orphan.postedAt(), orphan.revision())))
        .containsExactly(SourceProblem.INCONSISTENT);
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  void anActionWithoutItsLedgerRowOrWithAnotherAmountMakesTheInvoiceInconsistent() {
    var a = issued(student(), 600);
    var receipt = receipt(a.student(), 600);
    tick();
    // An action row inside the cut whose ledger row was never published.
    var head = fence();
    long revision = (Long) head.get("ledger_revision");
    var at = ((Timestamp) head.get("last_posted_at")).toInstant();
    tx.executeWithoutResult(
        s -> insertAction(UUID.randomUUID(), receipt, a.invoice(), 100, revision, at));
    assertThat(reasons(a, capture())).containsExactly(SourceProblem.INCONSISTENT);

    // A ledger row whose action names another amount does not reconcile either.
    var b = issued(student(), 600);
    var other = receipt(b.student(), 600);
    var source = UUID.randomUUID();
    var published =
        tx.execute(s -> {
          var p = publish(b, Kind.RECEIPT, -100, source);
          insertAction(source, other, b.invoice(), 99, p.revision(), p.postedAt());
          return p;
        });
    assertThat(reasons(b, new BalanceReference(published.postedAt(), published.revision())))
        .containsExactly(SourceProblem.INCONSISTENT);
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  void actionAndReceiptRowsAreImmutable() {
    var a = issued(student(), 600);
    var receipt = receipt(a.student(), 600);
    var command = confirm(receipt, a.invoice(), 600, "0");
    actions.post(command);
    assertThat(
            sqlState(() ->
                jdbc.update(
                    "UPDATE finance_payment_posting_action SET amount_vnd=1 WHERE id=?",
                    command.actionId())))
        .isEqualTo("23514");
    assertThat(
            sqlState(() ->
                jdbc.update(
                    "DELETE FROM finance_payment_posting_action WHERE id=?", command.actionId())))
        .isEqualTo("23514");
    assertThat(
            sqlState(() ->
                jdbc.update("UPDATE finance_payment_receipt SET amount_vnd=1 WHERE id=?", receipt)))
        .isEqualTo("23514");
    assertThat(
            sqlState(() -> jdbc.update("DELETE FROM finance_payment_receipt WHERE id=?", receipt)))
        .isEqualTo("23514");
  }

  private static String sqlState(Runnable statement) {
    try {
      statement.run();
      return "accepted";
    } catch (RuntimeException error) {
      Throwable cause = error;
      while (cause.getCause() != null) cause = cause.getCause();
      return cause instanceof SQLException sql ? sql.getSQLState() : cause.toString();
    }
  }

  // ---- fixtures ----------------------------------------------------------------------------

  private record Issued(UUID invoice, UUID student) {}

  private record ActionRow(
      UUID receipt,
      String kind,
      UUID source,
      UUID target,
      long amount,
      UUID corrects,
      String revision,
      long ledgerRevision,
      Instant postedAt,
      UUID actor) {
    ActionRow(
        UUID receipt,
        String kind,
        UUID source,
        UUID target,
        long amount,
        UUID corrects,
        String revision,
        PostingResult result) {
      this(
          receipt,
          kind,
          source,
          target,
          amount,
          corrects,
          revision,
          result.ledgerRevision(),
          result.postedAt(),
          null);
    }
  }

  private ActionRow action(UUID id) {
    return jdbc.queryForObject(
        "SELECT * FROM finance_payment_posting_action WHERE id=?",
        (rs, n) -> {
          var row =
              new ActionRow(
                  rs.getObject("receipt_id", UUID.class),
                  rs.getString("kind"),
                  rs.getObject("source_invoice_id", UUID.class),
                  rs.getObject("target_invoice_id", UUID.class),
                  rs.getBigDecimal("amount_vnd").longValueExact(),
                  rs.getObject("corrects_action_id", UUID.class),
                  rs.getString("expected_receipt_revision"),
                  rs.getLong("ledger_revision"),
                  rs.getTimestamp("posted_at").toInstant(),
                  null);
          assertThat(rs.getObject("actor_id", UUID.class)).isEqualTo(actor);
          return row;
        },
        id);
  }

  private void refused(ReceiptPostingCommand command, String code) {
    var fence = fence();
    var rows = count("SELECT count(*) FROM finance_payment_posting_action");
    var requests = count("SELECT count(*) FROM finance_request");
    assertThatThrownBy(() -> actions.post(command))
        .isInstanceOfSatisfying(
            DomainException.class, error -> assertThat(error.code()).isEqualTo(code));
    assertThat(fence()).isEqualTo(fence);
    assertThat(count("SELECT count(*) FROM finance_payment_posting_action")).isEqualTo(rows);
    assertThat(count("SELECT count(*) FROM finance_request")).isEqualTo(requests);
  }

  private void tick() {
    clock.set(clock.instant().plusSeconds(1));
  }

  private BalanceReference capture() {
    return balances.capture(clock.instant());
  }

  private Map<String, Object> fence() {
    return jdbc.queryForMap(
        "SELECT ledger_revision,last_posted_at,last_notice_position,last_readiness_position"
            + " FROM finance_publication_fence WHERE id=1");
  }

  private ReceiptPostingCommand confirm(UUID receipt, UUID target, long amount, String revision) {
    return command(
        receipt,
        Action.CONFIRM,
        Optional.empty(),
        Optional.of(target),
        amount,
        Optional.empty(),
        revision);
  }

  private ReceiptPostingCommand reverse(
      UUID receipt, UUID corrects, UUID source, long amount, String revision) {
    return command(
        receipt,
        Action.REVERSE,
        Optional.of(source),
        Optional.empty(),
        amount,
        Optional.of(corrects),
        revision);
  }

  private ReceiptPostingCommand move(
      UUID receipt, UUID corrects, UUID source, UUID target, long amount, String revision) {
    return command(
        receipt,
        Action.MOVE,
        Optional.of(source),
        Optional.of(target),
        amount,
        Optional.of(corrects),
        revision);
  }

  private ReceiptPostingCommand command(
      UUID receipt,
      Action action,
      Optional<UUID> source,
      Optional<UUID> target,
      long amount,
      Optional<UUID> corrects,
      String revision) {
    return new ReceiptPostingCommand(
        UUID.randomUUID(),
        receipt,
        action,
        source,
        target,
        BigInteger.valueOf(amount),
        revision,
        corrects,
        new TrustedActor(actor, clock.instant()));
  }

  private ReceiptPostingCommand reauthorized(ReceiptPostingCommand c) {
    return new ReceiptPostingCommand(
        c.actionId(),
        c.receiptId(),
        c.action(),
        c.sourceInvoiceId(),
        c.targetInvoiceId(),
        c.amountVnd(),
        c.expectedReceiptRevision(),
        c.correctsActionId(),
        new TrustedActor(actor, clock.instant()));
  }

  private static ReceiptPostingCommand withAmount(ReceiptPostingCommand c, long amount) {
    return new ReceiptPostingCommand(
        c.actionId(),
        c.receiptId(),
        c.action(),
        c.sourceInvoiceId(),
        c.targetInvoiceId(),
        BigInteger.valueOf(amount),
        c.expectedReceiptRevision(),
        c.correctsActionId(),
        c.actor());
  }

  private List<String> ledgerKinds(UUID action) {
    return jdbc.queryForList(
        "SELECT kind FROM finance_ledger_event WHERE source_id=? ORDER BY event_ordinal",
        String.class,
        action);
  }

  private BalanceRow row(Issued issued, BalanceReference reference) {
    return balances
        .read(
            reference,
            new BalanceFilter(
                Optional.of(Set.of(issued.student())),
                Optional.empty(),
                Optional.empty(),
                BalanceFilter.Status.ALL),
            Optional.empty(),
            100,
            Optional.empty())
        .rows()
        .stream()
        .filter(r -> r.invoiceId().equals(issued.invoice()))
        .findFirst()
        .orElseThrow();
  }

  private long outstanding(Issued issued, BalanceReference reference) {
    var row = row(issued, reference);
    assertThat(row.completenessReasons()).isEmpty();
    return row.positiveOutstanding().longValueExact();
  }

  private Set<SourceProblem> reasons(Issued issued, BalanceReference reference) {
    return row(issued, reference).completenessReasons();
  }

  private UUID receipt(UUID student, long amount) {
    var id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO finance_payment_receipt(id,student_account_id,amount_vnd,recorded_by,"
            + "recorded_at) VALUES (?,?,?,?,?)",
        id,
        student,
        BigDecimal.valueOf(amount),
        actor,
        Timestamp.from(base));
    return id;
  }

  private void insertAction(
      UUID id, UUID receipt, UUID target, long amount, long revision, Instant at) {
    jdbc.update(
        "INSERT INTO finance_payment_posting_action(id,receipt_id,kind,target_invoice_id,"
            + "amount_vnd,expected_receipt_revision,actor_id,ledger_revision,posted_at)"
            + " VALUES (?,?,'CONFIRM',?,?,'0',?,?,?)",
        id,
        receipt,
        target,
        BigDecimal.valueOf(amount),
        actor,
        revision,
        Timestamp.from(at));
  }

  /** A synthetic ledger row published without any F16 action. */
  private PublicationWriteRepository.Published ledger(
      Issued issued, Kind kind, long amount, UUID source) {
    tick();
    return tx.execute(s -> publish(issued, kind, amount, source));
  }

  private PublicationWriteRepository.Published publish(
      Issued issued, Kind kind, long amount, UUID source) {
    guards.lock(Set.of(issued.student()));
    invoiceLocks.lock(Set.of(identity(issued)));
    return publication.publish(
        List.of(
            new Posting(
                UUID.randomUUID(),
                issued.invoice(),
                kind,
                BigInteger.valueOf(amount),
                source,
                actor)),
        List.of(),
        clock.instant());
  }

  private InvoiceIdentity identity(Issued issued) {
    return new InvoiceIdentity(issued.invoice(), issued.student(), DECEMBER);
  }

  /** A posted charge adjustment with its source correction, as PostedBalanceQueryIT builds it. */
  private PublicationWriteRepository.Published adjustment(Issued issued, long amount) {
    UUID evidence = UUID.randomUUID(), correction = UUID.randomUUID(), id = UUID.randomUUID();
    var at = clock.instant();
    new EvidenceWriteRepositoryAdapter(new NamedParameterJdbcTemplate(jdbc))
        .store(
            FinanceEvidence.create(
                evidence,
                FinanceEvidence.Kind.CORRECTION,
                "text/plain",
                ("Synthetic racing correction " + id).getBytes(StandardCharsets.UTF_8),
                actor,
                at));
    jdbc.update(
        "INSERT INTO finance_source_correction(id,source_kind,source_id,previous_revision,"
            + "corrected_revision,evidence_reference,reason,actor_id,recorded_at)"
            + " VALUES (?,'READING',?,'1','2',?,'Synthetic racing correction',?,?)",
        correction,
        UUID.randomUUID(),
        evidence,
        actor,
        Timestamp.from(at));
    var published = publish(issued, Kind.ADJUSTMENT, amount, id);
    jdbc.update(
        "INSERT INTO finance_adjustment(id,invoice_id,amount,reason,actor,posted_at,service_period,"
            + "source_correction_identity,ledger_revision)"
            + " VALUES (?,?,?,'Synthetic racing correction',?,?,'2026-12-01',?,?)",
        id,
        issued.invoice(),
        amount,
        actor,
        Timestamp.from(published.postedAt()),
        correction,
        published.revision());
    return published;
  }

  private void waitUntilBlocked() throws InterruptedException {
    for (int i = 0; i < 100; i++) {
      Integer waiting =
          jdbc.queryForObject(
              "SELECT count(*) FROM pg_stat_activity WHERE datname=current_database()"
                  + " AND wait_event_type='Lock'",
              Integer.class);
      if (waiting != null && waiting > 0) return;
      Thread.sleep(50);
    }
    throw new IllegalStateException("The posting never waited for a lock");
  }

  private static void await(CountDownLatch release) {
    try {
      if (!release.await(15, TimeUnit.SECONDS))
        throw new IllegalStateException("Release timed out");
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }

  private String probe(ExecutorService pool, String table, String column, Object key) {
    try {
      return pool.submit(
              () -> {
                try {
                  tx.executeWithoutResult(s ->
                      jdbc.queryForList(
                          "SELECT 1 FROM " + table + " WHERE " + column + "=? FOR UPDATE NOWAIT",
                          key));
                  return "free";
                } catch (RuntimeException error) {
                  Throwable cause = error;
                  while (cause.getCause() != null) cause = cause.getCause();
                  return cause instanceof SQLException sql ? sql.getSQLState() : cause.toString();
                }
              })
          .get(10, TimeUnit.SECONDS);
    } catch (InterruptedException | ExecutionException | TimeoutException error) {
      throw new IllegalStateException(error);
    }
  }

  private int count(String sql, Object... args) {
    return jdbc.queryForObject(sql, Integer.class, args);
  }

  private UUID account(String classification) {
    var id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,"
            + "updated_at) VALUES (?,?,?,?,'synthetic',now(),now())",
        id,
        id + "@example.invalid",
        classification,
        "STAFF".equals(classification) ? "Synthetic Finance Staff" : null);
    return id;
  }

  private UUID student() {
    var student = account("STUDENT");
    jdbc.update(
        "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,"
            + "updated_at) VALUES (?,?,'Synthetic payment','PENDING',now(),now(),now())",
        student,
        student.toString().replace("-", "").substring(0, 20));
    return student;
  }

  private Issued issued(UUID student, long total) {
    var invoice = UUID.randomUUID();
    var result = UUID.randomUUID();
    var basis = UUID.randomUUID();
    var housing = new HousingFixtures(jdbc);
    var date = LocalDate.of(2026, 1, 1);
    var building = housing.building(1);
    var type = housing.roomType("Synthetic-" + invoice, 1, 100, "ACTIVE", date);
    var room = housing.room(building, "1", type, date);
    var line =
        new BillingIssueRecord.Line(
            UUID.randomUUID(),
            room,
            type.id(),
            DECEMBER,
            BillingIssueRecord.Kind.RENT,
            1,
            DECEMBER.lengthOfMonth(),
            BigDecimal.ONE,
            "{\"synthetic\":true}",
            BigInteger.valueOf(total),
            "S2-F15-VND-HALFUP-LR-UUID-BYTE-V1",
            "synthetic-assignment",
            "{\"synthetic\":true}",
            "synthetic-rent",
            null,
            null);
    tx.executeWithoutResult(status -> {
      jdbc.update(
          "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,"
              + "current_revision_id) VALUES (?,?,?,1,'PREVIEW',?)",
          result,
          student,
          DECEMBER,
          basis);
      jdbc.update(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,"
              + "source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,'PREVIEW','{}',"
              + "'{\"complete\":true}',?,?)",
          basis,
          result,
          Timestamp.from(base.minusSeconds(1)),
          actor);
      guards.lock(Set.of(student));
      issues.issue(
          List.of(
              new BillingIssueRecord(
                  invoice,
                  result,
                  basis,
                  student,
                  DECEMBER,
                  LocalDate.ofInstant(base, ZoneOffset.UTC).plusDays(30),
                  BigInteger.valueOf(total),
                  List.of(line))),
          List.of(),
          actor,
          base);
    });
    return new Issued(invoice, student);
  }
}
