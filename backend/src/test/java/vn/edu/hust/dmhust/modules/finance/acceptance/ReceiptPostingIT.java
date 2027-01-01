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
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PostedBalanceReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.*;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPostingCommand.Action;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPostingCommand.TrustedActor;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.MonthResultWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.support.PaymentActionTestRows;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.notification.application.notice.ManageNoticeHandler;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.modules.notification.support.FeedPositionPin;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.support.*;

/**
 * C's side of {@code ReceiptPosting} against PostgreSQL (S2-F15 receipt-posting-handoff-v1, record
 * 29 P-1 to P-7). C-F16 is simulated: the test supplies the trusted command and a {@link
 * ReceiptLock} that records its call, probes the locks C already holds, or refuses.
 */
@SpringBootTest(
    properties = {"spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml"})
@ActiveProfiles("test")
@Import(MutableClockConfig.class)
class ReceiptPostingIT {
  private static final String URL =
      SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml");
  private static final LocalDate DECEMBER = LocalDate.of(2026, 12, 1);
  private static final LocalDate NOVEMBER = LocalDate.of(2026, 11, 1);

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry r) {
    r.add("DB_URL", () -> URL);
    r.add("DB_USERNAME", SharedPostgres.CONTAINER::getUsername);
    r.add("DB_PASSWORD", SharedPostgres.CONTAINER::getPassword);
  }

  @Autowired JdbcTemplate jdbc;
  @Autowired TransactionTemplate tx;
  @Autowired MutableClock clock;
  @Autowired ObjectMapper json;
  @Autowired ReceiptPosting posting;
  @Autowired FinanceBillingGuard guards;
  @Autowired BillingIssueWriteRepository issues;
  @Autowired PublicationWriteRepository publication;
  @Autowired EvidenceWriteRepository evidence;
  @Autowired SourceCorrectionWriteRepository origins;
  @Autowired PostedBalanceReadRepository balances;
  @Autowired FinancialOutcomeFeed financialFeed;
  @Autowired ManageNoticeHandler notices;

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

  // ---- effects -----------------------------------------------------------------------------

  @Test
  @Tag("AC-S2-F15-008-01")
  @Tag("AC-S2-F15-009-03")
  void confirmReverseAndMoveEachPostOneRevisionWithOutcomesForEveryAffectedStudent()
      throws Exception {
    var a = issued(student(), DECEMBER, 600);
    var b = issued(student(), DECEMBER, 700);
    var receipt = UUID.randomUUID();
    var lock = new RecordingLock();

    var confirm = confirm(receipt, a.invoice(), 600);
    var confirmed = post(confirm, lock);
    assertThat(confirmed.actionId()).isEqualTo(confirm.actionId());
    assertThat(confirmed.affectedInvoiceIds()).containsExactly(a.invoice());
    assertThat(confirmed.affectedStudentIds()).containsExactly(a.student());
    assertThat(confirmed.reference())
        .isEqualTo(new BalanceReference(confirmed.postedAt(), confirmed.ledgerRevision()));
    assertThat(ledger(confirm.actionId()))
        .containsExactly(row(a.invoice(), "RECEIPT", -600, confirmed.ledgerRevision()));
    assertThat(outcomes(confirm.actionId()))
        .containsExactlyInAnyOrder(
            outcome("NOTICE", "PAYMENT_CLAIM_CONFIRMED", a.student(), a.student(), confirmed),
            outcome("READINESS", "FINANCIAL_READINESS_CHANGED", a.student(), null, confirmed));
    assertThat(outstanding(a.invoice(), confirmed.reference())).isEqualTo(0);

    var reverse = reverse(receipt, confirm.actionId(), a.invoice(), 200);
    var reversed = post(reverse, lock);
    assertThat(reversed.ledgerRevision()).isEqualTo(confirmed.ledgerRevision() + 1);
    assertThat(ledger(reverse.actionId()))
        .containsExactly(row(a.invoice(), "REVERSAL", 200, reversed.ledgerRevision()));
    assertThat(outcomes(reverse.actionId()))
        .containsExactlyInAnyOrder(
            outcome("NOTICE", "PAYMENT_POSTING_CORRECTED", a.student(), a.student(), reversed),
            outcome("READINESS", "FINANCIAL_READINESS_CHANGED", a.student(), null, reversed));
    assertThat(outstanding(a.invoice(), reversed.reference())).isEqualTo(200);

    // P-4: the move target belongs to another student; both owners get a notice and a signal.
    var move = move(receipt, confirm.actionId(), a.invoice(), b.invoice(), 300);
    var moved = post(move, lock);
    assertThat(moved.ledgerRevision()).isEqualTo(reversed.ledgerRevision() + 1);
    assertThat(moved.affectedInvoiceIds()).containsExactlyInAnyOrder(a.invoice(), b.invoice());
    assertThat(moved.affectedStudentIds()).containsExactlyInAnyOrder(a.student(), b.student());
    assertThat(ledger(move.actionId()))
        .containsExactly(
            row(a.invoice(), "REVERSAL", 300, moved.ledgerRevision()),
            row(b.invoice(), "RECEIPT", -300, moved.ledgerRevision()));
    assertThat(moved.postingIds()).hasSize(2);
    assertThat(outcomes(move.actionId()))
        .containsExactlyInAnyOrder(
            outcome("NOTICE", "PAYMENT_POSTING_CORRECTED", a.student(), a.student(), moved),
            outcome("NOTICE", "PAYMENT_POSTING_CORRECTED", b.student(), b.student(), moved),
            outcome("READINESS", "FINANCIAL_READINESS_CHANGED", a.student(), null, moved),
            outcome("READINESS", "FINANCIAL_READINESS_CHANGED", b.student(), null, moved));
    assertThat(outstanding(a.invoice(), moved.reference())).isEqualTo(500);
    assertThat(outstanding(b.invoice(), moved.reference())).isEqualTo(400);
    assertThat(lock.calls).containsExactly(receipt, receipt, receipt);

    // One audit entry per committed action, target = the F16 action (P-5/AU-8).
    assertThat(audit(confirm.actionId())).containsExactly("PAYMENT_POSTED");
    assertThat(audit(reverse.actionId())).containsExactly("PAYMENT_POSTING_CORRECTED");
    assertThat(audit(move.actionId())).containsExactly("PAYMENT_POSTING_CORRECTED");
    var values =
        json.readTree(
            jdbc.queryForObject(
                "SELECT new_values::text FROM audit_event WHERE target_type='PAYMENT_ACTION' AND"
                    + " target_id=?",
                String.class,
                move.actionId().toString()));
    assertThat(values.get("action").asText()).isEqualTo("MOVE");
    assertThat(values.get("amountVnd").asText()).isEqualTo("300");
    assertThat(values.get("correctsActionId").asText()).isEqualTo(confirm.actionId().toString());
  }

  @Test
  @Tag("AC-S2-F17-001-01")
  @Tag("AC-S2-F17-001-02")
  @Tag("AC-S2-F17-001-04")
  @Tag("AC-S2-F17-001-06")
  void issuedConfirmedAndCorrectedPostingsReachTheirOwnersOnceInC2sOrder() {
    long head =
        jdbc.queryForObject(
            "SELECT last_notice_position FROM finance_publication_fence WHERE id=1", Long.class);
    try (var pin = FeedPositionPin.at(jdbc, NoticeSource.FINANCE, head)) {
      // 2.08 is stopped while C's real issuance and receipt postings commit
      var a = issued(student(), DECEMBER, 600);
      var b = issued(student(), DECEMBER, 700);
      var receipt = UUID.randomUUID();
      var lock = new RecordingLock();
      var confirm = confirm(receipt, a.invoice(), 600);
      post(confirm, lock);
      var reverse = reverse(receipt, confirm.actionId(), a.invoice(), 200);
      post(reverse, lock);
      var move = move(receipt, confirm.actionId(), a.invoice(), b.invoice(), 300);
      post(move, lock);
      List<String> fed =
          financialFeed.readAfter(head, 200).events().stream()
              .map(vn.edu.hust.dmhust.modules.finance.contract.OutcomeEvent::eventId)
              .toList();

      // it resumes, one outcome per poll
      List<String> appeared = new ArrayList<>();
      while (notices.poll(NoticeSource.FINANCE, 1) > 0) {
        for (String id : financeNoticeEvents(head)) {
          if (!appeared.contains(id)) appeared.add(id);
        }
      }

      assertThat(fed).hasSize(6);
      assertThat(appeared).as("in C's order, each once").containsExactlyElementsOf(fed);
      assertThat(pin.position()).isEqualTo(head + 6);
      // a correction is a new notice on the correcting action; the earlier notices stay
      assertThat(financeNotices(a.student()))
          .containsExactly(
              "INVOICE_ISSUED|INVOICE|" + a.invoice(),
              "PAYMENT_CLAIM_CONFIRMED|PAYMENT_ACTION|" + confirm.actionId(),
              "PAYMENT_POSTING_CORRECTED|PAYMENT_ACTION|" + reverse.actionId(),
              "PAYMENT_POSTING_CORRECTED|PAYMENT_ACTION|" + move.actionId());
      assertThat(financeNotices(b.student()))
          .containsExactly(
              "INVOICE_ISSUED|INVOICE|" + b.invoice(),
              "PAYMENT_POSTING_CORRECTED|PAYMENT_ACTION|" + move.actionId());

      // read again, as after a crash before the position was saved: still one notice each
      pin.rewindTo(head);
      while (notices.poll(NoticeSource.FINANCE, 4) > 0) {
        // read everything again
      }
      assertThat(financeNoticeEvents(head)).hasSize(6);
    }
  }

  private List<String> financeNoticeEvents(long head) {
    return jdbc.queryForList(
        "SELECT n.source_event_id FROM notice n JOIN finance_outcome o"
            + " ON o.event_id::text = n.source_event_id AND o.stream = 'NOTICE'"
            + " WHERE n.source = 'FINANCE' AND o.position > ? ORDER BY o.position",
        String.class,
        head);
  }

  private List<String> financeNotices(UUID student) {
    return jdbc.queryForList(
        "SELECT n.kind || '|' || n.record_type || '|' || n.record_ref FROM notice n"
            + " JOIN finance_outcome o ON o.event_id::text = n.source_event_id"
            + " AND o.stream = 'NOTICE'"
            + " WHERE n.source = 'FINANCE' AND n.recipient_account_id = ? ORDER BY o.position",
        String.class,
        student);
  }

  @Test
  @Tag("AC-S2-F15-008-01")
  void partialReversalIsAllowedAndOverReversalOrAnyMismatchIsRefusedWithoutRows() {
    var a = issued(student(), DECEMBER, 600);
    var b = issued(student(), DECEMBER, 600);
    var receipt = UUID.randomUUID();
    var lock = new RecordingLock();
    var confirm = confirm(receipt, a.invoice(), 600);
    post(confirm, lock);
    post(reverse(receipt, confirm.actionId(), a.invoice(), 400), lock);

    // 200 is still effective: 300 is an over-reversal.
    refused(reverse(receipt, confirm.actionId(), a.invoice(), 300), "RECEIPT_POSTING_CONFLICT");
    refused(
        move(receipt, confirm.actionId(), a.invoice(), b.invoice(), 201),
        "RECEIPT_POSTING_CONFLICT");
    // Wrong source invoice, another receipt, an action that is not a posted receipt.
    refused(reverse(receipt, confirm.actionId(), b.invoice(), 1), "RECEIPT_POSTING_CONFLICT");
    refused(
        reverse(UUID.randomUUID(), confirm.actionId(), a.invoice(), 1), "RECEIPT_POSTING_CONFLICT");
    refused(reverse(receipt, UUID.randomUUID(), a.invoice(), 1), "RECEIPT_POSTING_CONFLICT");
    // An unknown invoice is not an issued invoice.
    refused(confirm(receipt, UUID.randomUUID(), 1), "RECEIPT_POSTING_CONFLICT");

    var last = reverse(receipt, confirm.actionId(), a.invoice(), 200);
    var settled = post(last, lock);
    assertThat(outstanding(a.invoice(), settled.reference())).isEqualTo(600);
    // The corrected action is fully superseded; a REVERSE has no receipt to correct.
    refused(reverse(receipt, confirm.actionId(), a.invoice(), 1), "RECEIPT_POSTING_CONFLICT");
    refused(reverse(receipt, last.actionId(), a.invoice(), 1), "RECEIPT_POSTING_CONFLICT");
  }

  @Test
  @Tag("AC-S2-F15-008-01")
  void aMovedReceiptCanBeCorrectedOnItsNewInvoiceIncludingAReopenedResult() {
    var a = issued(student(), DECEMBER, 600);
    var b = issued(student(), DECEMBER, 600);
    reopen(b);
    assertThat(
            jdbc.queryForObject(
                "SELECT state FROM finance_month_result WHERE id=?", String.class, b.result()))
        .isEqualTo("PREVIEW");
    var receipt = UUID.randomUUID();
    var lock = new RecordingLock();
    var confirm = confirm(receipt, a.invoice(), 500);
    post(confirm, lock);

    // P-4: the target's result is reopened (PREVIEW); the invoice is still issued.
    var move = move(receipt, confirm.actionId(), a.invoice(), b.invoice(), 500);
    var moved = post(move, lock);
    assertThat(ledger(move.actionId()))
        .containsExactly(
            row(a.invoice(), "REVERSAL", 500, moved.ledgerRevision()),
            row(b.invoice(), "RECEIPT", -500, moved.ledgerRevision()));
    refused(reverse(receipt, confirm.actionId(), a.invoice(), 1), "RECEIPT_POSTING_CONFLICT");

    var back = reverse(receipt, move.actionId(), b.invoice(), 500);
    var reversed = post(back, lock);
    assertThat(outstanding(b.invoice(), reversed.reference())).isEqualTo(600);
    assertThat(outstanding(a.invoice(), reversed.reference())).isEqualTo(600);
  }

  @Test
  @Tag("AC-S2-F15-008-01")
  @Tag("AC-S2-F15-007-04")
  void excessReceiptIsCreditOnItsOwnInvoiceAndEarlierReferencesStayUnchanged() {
    var student = student();
    var owed = issued(student, NOVEMBER, 600);
    var paid = issued(student, DECEMBER, 500);
    var before = balances.capture(clock.instant());
    clock.set(clock.instant().plusSeconds(1));

    var result = post(confirm(UUID.randomUUID(), paid.invoice(), 700), new RecordingLock());

    var now = page(student, result.reference());
    assertThat(row(now, paid.invoice()).credit()).isEqualTo(BigInteger.valueOf(200));
    assertThat(row(now, paid.invoice()).positiveOutstanding()).isEqualTo(BigInteger.ZERO);
    assertThat(row(now, owed.invoice()).positiveOutstanding()).isEqualTo(BigInteger.valueOf(600));
    assertThat(now.totals().positiveOutstanding()).isEqualTo(BigInteger.valueOf(600));
    assertThat(now.totals().credit()).isEqualTo(BigInteger.valueOf(200));

    var earlier = page(student, before);
    assertThat(row(earlier, paid.invoice()).netReceipts()).isEqualTo(BigInteger.ZERO);
    assertThat(row(earlier, paid.invoice()).positiveOutstanding())
        .isEqualTo(BigInteger.valueOf(500));
    assertThat(before.ledgerRevision()).isLessThan(result.ledgerRevision());
  }

  // ---- replay ------------------------------------------------------------------------------

  @Test
  @Tag("AC-S2-F15-008-01")
  void aReplayReturnsTheOriginalResultAndAChangedPayloadConflicts() {
    var a = issued(student(), DECEMBER, 600);
    var receipt = UUID.randomUUID();
    var lock = new RecordingLock();
    var command = confirm(receipt, a.invoice(), 400);
    var original = post(command, lock);

    clock.set(clock.instant().plusSeconds(5));
    var reauthorized =
        new ReceiptPostingCommand(
            command.actionId(),
            receipt,
            Action.CONFIRM,
            Optional.empty(),
            command.targetInvoiceId(),
            command.amountVnd(),
            command.expectedReceiptRevision(),
            Optional.empty(),
            new TrustedActor(actor, clock.instant()));
    assertThat(post(command, lock)).isEqualTo(original);
    assertThat(post(reauthorized, lock)).isEqualTo(original);
    assertThat(lock.calls).hasSize(1);
    assertThat(ledger(command.actionId())).hasSize(1);
    assertThat(audit(command.actionId())).hasSize(1);

    var changedAmount = withAmount(command, 401);
    refused(changedAmount, "IDEMPOTENCY_CONFLICT");
    var otherReceipt =
        new ReceiptPostingCommand(
            command.actionId(),
            UUID.randomUUID(),
            Action.CONFIRM,
            Optional.empty(),
            command.targetInvoiceId(),
            command.amountVnd(),
            command.expectedReceiptRevision(),
            Optional.empty(),
            command.actor());
    refused(otherReceipt, "IDEMPOTENCY_CONFLICT");
    var otherActor =
        new ReceiptPostingCommand(
            command.actionId(),
            receipt,
            Action.CONFIRM,
            Optional.empty(),
            command.targetInvoiceId(),
            command.amountVnd(),
            command.expectedReceiptRevision(),
            Optional.empty(),
            new TrustedActor(account("STAFF"), clock.instant()));
    refused(otherActor, "IDEMPOTENCY_CONFLICT");
    assertThat(ledger(command.actionId())).hasSize(1);
    assertThat(
            count(
                "SELECT count(*) FROM finance_request WHERE operation='RECEIPT_POSTING_V1' AND"
                    + " request_id=?",
                command.actionId()))
        .isEqualTo(1);
  }

  // ---- transaction participation and lock order --------------------------------------------

  @Test
  @Tag("AC-S2-F15-008-01")
  void aRefusingReceiptLockOrALaterRollbackLeavesNoLedgerOutcomeCounterOrRequest() {
    var a = issued(student(), DECEMBER, 600);
    var command = confirm(UUID.randomUUID(), a.invoice(), 600);
    var fence = fence();

    assertThatThrownBy(() ->
            tx.execute(s ->
                posting.apply(
                    command,
                    (receipt, revision) -> {
                      throw new IllegalStateException("Stale receipt revision");
                    })))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("Stale receipt revision");
    assertNothingPosted(command.actionId(), fence);

    // The caller's transaction rolls back after a successful apply: nothing survives either.
    tx.executeWithoutResult(s -> {
      posting.apply(command, new RecordingLock());
      s.setRollbackOnly();
    });
    assertNothingPosted(command.actionId(), fence);

    var committed = post(command, new RecordingLock());
    assertThat(committed.ledgerRevision()).isEqualTo((Long) fence.get("ledger_revision") + 1);
  }

  @Test
  @Tag("AC-S2-F15-008-01")
  void applyRequiresTheCallersTransaction() {
    var a = issued(student(), DECEMBER, 600);
    var command = confirm(UUID.randomUUID(), a.invoice(), 600);
    var fence = fence();
    assertThatThrownBy(() -> posting.apply(command, new RecordingLock()))
        .isInstanceOf(IllegalTransactionStateException.class);
    assertNothingPosted(command.actionId(), fence);
  }

  @Test
  @Tag("AC-S2-F15-008-01")
  void theReceiptLockRunsOnceAfterTheGuardAndInvoiceLocksAndBeforeTheFence() throws Exception {
    var a = issued(student(), DECEMBER, 600);
    var b = issued(student(), DECEMBER, 600);
    var receipt = UUID.randomUUID();
    var confirm = confirm(receipt, a.invoice(), 600);
    post(confirm, new RecordingLock());

    var probes = new LinkedHashMap<String, String>();
    var calls = new AtomicInteger();
    try (var pool = Executors.newSingleThreadExecutor()) {
      ReceiptLock probing =
          (id, revision) -> {
            calls.incrementAndGet();
            assertThat(id).isEqualTo(receipt);
            assertThat(revision).isEqualTo("rev-1");
            probes.put("guard " + a.student(), probe(pool, "finance_student_guard", a.student()));
            probes.put("guard " + b.student(), probe(pool, "finance_student_guard", b.student()));
            probes.put("invoice " + a.invoice(), probe(pool, "finance_invoice", a.invoice()));
            probes.put("invoice " + b.invoice(), probe(pool, "finance_invoice", b.invoice()));
            probes.put("fence", probe(pool, "finance_publication_fence", 1));
          };
      post(move(receipt, confirm.actionId(), a.invoice(), b.invoice(), 100), probing);
    }
    assertThat(calls).hasValue(1);
    assertThat(probes)
        .containsEntry("guard " + a.student(), "55P03")
        .containsEntry("guard " + b.student(), "55P03")
        .containsEntry("invoice " + a.invoice(), "55P03")
        .containsEntry("invoice " + b.invoice(), "55P03")
        .containsEntry("fence", "free");
  }

  // ---- fixtures ----------------------------------------------------------------------------

  private static final class RecordingLock implements ReceiptLock {
    final List<UUID> calls = new ArrayList<>();

    @Override
    public void lockAndRecheck(UUID receiptId, String expectedReceiptRevision) {
      assertThat(expectedReceiptRevision).isEqualTo("rev-1");
      calls.add(receiptId);
    }
  }

  private record Issued(UUID invoice, UUID student, UUID result) {}

  private record Ledger(UUID invoice, String kind, long amount, long revision) {}

  private record Out(
      String stream,
      String type,
      UUID owner,
      UUID recipient,
      String recordType,
      String recordRef,
      long revision) {}

  private static Ledger row(UUID invoice, String kind, long amount, long revision) {
    return new Ledger(invoice, kind, amount, revision);
  }

  private static Out outcome(
      String stream, String type, UUID owner, UUID recipient, PostingResult result) {
    return new Out(
        stream,
        type,
        owner,
        recipient,
        "PAYMENT_ACTION",
        result.actionId().toString(),
        result.ledgerRevision());
  }

  /**
   * Posts in one transaction and, when the simulated F16 lock ran (not a replay), records the F16
   * action row that the posted balance reconciles with (P-6, record 31).
   */
  private PostingResult post(ReceiptPostingCommand command, ReceiptLock lock) {
    return tx.execute(s -> {
      var locked = new boolean[1];
      var result =
          posting.apply(
              command,
              (receipt, revision) -> {
                lock.lockAndRecheck(receipt, revision);
                locked[0] = true;
              });
      if (locked[0]) PaymentActionTestRows.record(jdbc, command, result);
      return result;
    });
  }

  private void refused(ReceiptPostingCommand command, String code) {
    var fence = fence();
    var requests =
        count(
            "SELECT count(*) FROM finance_request WHERE operation='RECEIPT_POSTING_V1' AND"
                + " request_id=?",
            command.actionId());
    assertThatThrownBy(() -> post(command, new RecordingLock()))
        .isInstanceOfSatisfying(
            DomainException.class, error -> assertThat(error.code()).isEqualTo(code));
    assertThat(fence()).isEqualTo(fence);
    assertThat(
            count(
                "SELECT count(*) FROM finance_request WHERE operation='RECEIPT_POSTING_V1' AND"
                    + " request_id=?",
                command.actionId()))
        .isEqualTo(requests);
  }

  private void assertNothingPosted(UUID action, Map<String, Object> fence) {
    assertThat(count("SELECT count(*) FROM finance_ledger_event WHERE source_id=?", action))
        .isZero();
    assertThat(count("SELECT count(*) FROM finance_outcome WHERE source_id=?", action)).isZero();
    assertThat(count("SELECT count(*) FROM finance_request WHERE request_id=?", action)).isZero();
    assertThat(audit(action)).isEmpty();
    assertThat(fence()).isEqualTo(fence);
  }

  private Map<String, Object> fence() {
    return jdbc.queryForMap(
        "SELECT ledger_revision,last_notice_position,last_readiness_position"
            + " FROM finance_publication_fence WHERE id=1");
  }

  private ReceiptPostingCommand confirm(UUID receipt, UUID target, long amount) {
    return command(
        receipt, Action.CONFIRM, Optional.empty(), Optional.of(target), amount, Optional.empty());
  }

  private ReceiptPostingCommand reverse(UUID receipt, UUID corrects, UUID source, long amount) {
    return command(
        receipt,
        Action.REVERSE,
        Optional.of(source),
        Optional.empty(),
        amount,
        Optional.of(corrects));
  }

  private ReceiptPostingCommand move(
      UUID receipt, UUID corrects, UUID source, UUID target, long amount) {
    return command(
        receipt,
        Action.MOVE,
        Optional.of(source),
        Optional.of(target),
        amount,
        Optional.of(corrects));
  }

  private ReceiptPostingCommand command(
      UUID receipt,
      Action action,
      Optional<UUID> source,
      Optional<UUID> target,
      long amount,
      Optional<UUID> corrects) {
    return new ReceiptPostingCommand(
        UUID.randomUUID(),
        receipt,
        action,
        source,
        target,
        BigInteger.valueOf(amount),
        "rev-1",
        corrects,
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

  private List<Ledger> ledger(UUID action) {
    return jdbc.query(
        "SELECT invoice_id,kind,signed_amount,ledger_revision FROM finance_ledger_event"
            + " WHERE source_id=? ORDER BY event_ordinal",
        (rs, n) ->
            new Ledger(
                rs.getObject("invoice_id", UUID.class),
                rs.getString("kind"),
                rs.getBigDecimal("signed_amount").longValueExact(),
                rs.getLong("ledger_revision")),
        action);
  }

  private List<Out> outcomes(UUID action) {
    return jdbc.query(
        "SELECT stream,type,owner,recipient,record_type,record_ref,ledger_revision"
            + " FROM finance_outcome WHERE source_id=?",
        (rs, n) ->
            new Out(
                rs.getString("stream"),
                rs.getString("type"),
                rs.getObject("owner", UUID.class),
                rs.getObject("recipient", UUID.class),
                rs.getString("record_type"),
                rs.getString("record_ref"),
                rs.getLong("ledger_revision")),
        action);
  }

  private List<String> audit(UUID action) {
    return jdbc.queryForList(
        "SELECT event_type FROM audit_event WHERE target_type='PAYMENT_ACTION' AND target_id=?"
            + " AND domain='FINANCE' AND actor_role='FINANCE_STAFF' AND outcome='SUCCESS'",
        String.class,
        action.toString());
  }

  private BalancePage page(UUID student, BalanceReference reference) {
    return balances.read(
        reference,
        new BalanceFilter(
            Optional.of(Set.of(student)),
            Optional.empty(),
            Optional.empty(),
            BalanceFilter.Status.ALL),
        Optional.empty(),
        100,
        Optional.empty());
  }

  private static BalanceRow row(BalancePage page, UUID invoice) {
    return page.rows().stream()
        .filter(r -> r.invoiceId().equals(invoice))
        .findFirst()
        .orElseThrow();
  }

  private long outstanding(UUID invoice, BalanceReference reference) {
    var owner =
        jdbc.queryForObject(
            "SELECT m.student_account_id FROM finance_invoice i JOIN finance_month_result m"
                + " ON m.id=i.month_result_id WHERE i.id=?",
            UUID.class,
            invoice);
    return row(page(owner, reference), invoice).positiveOutstanding().longValueExact();
  }

  private String probe(ExecutorService pool, String table, Object key) {
    String column =
        switch (table) {
          case "finance_student_guard" -> "student_account_id";
          default -> "id";
        };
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
        "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at) VALUES (?,?,'Synthetic receipt','PENDING',now(),now(),now())",
        student,
        student.toString().replace("-", "").substring(0, 20));
    return student;
  }

  private Issued issued(UUID student, LocalDate month, long total) {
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
            month,
            BillingIssueRecord.Kind.RENT,
            1,
            month.lengthOfMonth(),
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
          "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES (?,?,?,1,'PREVIEW',?)",
          result,
          student,
          month,
          basis);
      jdbc.update(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,'PREVIEW','{}','{\"complete\":true}',?,?)",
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
                  month,
                  LocalDate.ofInstant(base, ZoneOffset.UTC).plusDays(30),
                  BigInteger.valueOf(total),
                  List.of(line))),
          List.of(),
          actor,
          base);
    });
    return new Issued(invoice, student, result);
  }

  private void reopen(Issued issued) {
    var origin = UUID.randomUUID();
    var proof = UUID.randomUUID();
    tx.executeWithoutResult(status -> {
      evidence.store(
          FinanceEvidence.create(
              proof,
              FinanceEvidence.Kind.CORRECTION,
              "text/plain",
              ("Synthetic reopen " + proof).getBytes(StandardCharsets.UTF_8),
              actor,
              base.plusSeconds(1)));
      origins.insert(
          new SourceCorrection(
              origin,
              "SYNTHETIC_TARGET",
              issued.invoice(),
              "1",
              "2",
              proof,
              "Synthetic reopened result",
              actor,
              base.plusSeconds(2)));
      guards.lock(Set.of(issued.student()));
      new MonthResultWriteRepositoryAdapter(new NamedParameterJdbcTemplate(jdbc), publication)
          .reopen(
              issued.result(),
              2,
              origin,
              "{\"reopened\":true}",
              "{\"complete\":false}",
              actor,
              base.plusSeconds(3));
    });
  }
}
