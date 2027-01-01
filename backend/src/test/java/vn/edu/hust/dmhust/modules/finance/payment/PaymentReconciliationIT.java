package vn.edu.hust.dmhust.modules.finance.payment;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.accommodation.application.clearance.ManageClearanceHandler;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;
import vn.edu.hust.dmhust.modules.finance.application.payment.ManagePaymentClaimHandler;
import vn.edu.hust.dmhust.modules.finance.application.payment.ManageReceiptHandler;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceFilter;
import vn.edu.hust.dmhust.modules.finance.contract.BalancePage;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceRow;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.contract.FinancialReadinessQuery;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.finance.contract.ReadinessBlock;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord;
import vn.edu.hust.dmhust.modules.finance.domain.ChargeAdjustment;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.finance.domain.SourceCorrection;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.AdjustmentWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.BillingIssueWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.EvidenceWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.MonthResultWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Evidence;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Status;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Submission;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.SourceCorrectionWriteRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsAuthentication;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.LockWaits;
import vn.edu.hust.dmhust.support.SharedPostgres;

/** Real F16 claims and receipts, F15 ledger, and C-09 residency facts behind the C-10 offer. */
class PaymentReconciliationIT extends ResidencyIT {
  private static final String URL =
      SharedPostgres.migratedDatabase("db/changelog/test-fixtures.xml");
  private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final LocalDate JANUARY = LocalDate.of(2027, 1, 1);
  private static final LocalDate MARCH = LocalDate.of(2027, 3, 1);
  private static final LocalDate APRIL = LocalDate.of(2027, 4, 1);
  private static final byte[] PNG =
      Base64.getDecoder()
          .decode(
              "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGP4//8/AAX+Av4N70a4AAAAAElFTkSuQmCC");

  @DynamicPropertySource
  static void reconciliationDatabase(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", () -> URL);
    registry.add("DB_USERNAME", SharedPostgres.CONTAINER::getUsername);
    registry.add("DB_PASSWORD", SharedPostgres.CONTAINER::getPassword);
  }

  @Autowired private ManageClearanceHandler clearances;
  @Autowired private ManagePaymentClaimHandler claims;
  @Autowired private ManageReceiptHandler receipts;
  @Autowired private PostedBalanceQuery balances;
  @Autowired private FinancialReadinessQuery readiness;
  @Autowired private FinanceBillingGuard billing;
  @Autowired private MonthResultWriteRepository results;
  @Autowired private BillingIssueWriteRepository issueWriter;
  @Autowired private PublicationWriteRepository publication;
  @Autowired private EvidenceWriteRepository evidence;
  @Autowired private SourceCorrectionWriteRepository origins;
  @Autowired private AdjustmentWriteRepository adjustments;

  private LocalDate due;
  private Instant issued;
  private Instant paidAt;

  @BeforeEach
  void financeTimeline() {
    var previous =
        jdbc.queryForObject(
            "SELECT last_posted_at FROM finance_publication_fence WHERE id=1", Timestamp.class);
    due =
        previous == null
            ? LocalDate.of(2027, 4, 9)
            : LocalDate.ofInstant(previous.toInstant(), VIETNAM).plusDays(1);
    issued = hanoi(due, 9);
    paidAt = hanoi(due.plusDays(1), 9);
  }

  @Test
  @Tag("AC-S2-F16-006-01")
  @Tag("BR-S2-PAY-02")
  void reconcilesPinnedCutsAndLiveClearance() throws Exception {
    UUID assignment = allocated(room);
    UUID student = studentOf(assignment);
    clock.set(hanoi(MARCH, 9));
    checkIn(assignment, null);
    var departure = hanoi(LocalDate.of(2027, 4, 5), 9);
    clock.set(issued);
    checkOut(assignment, departure);
    UUID stay = (UUID) row(assignment).get("stay_id");
    String revision =
        jdbc.queryForObject(
            "SELECT revision::text FROM residency_stay WHERE id=?", String.class, stay);
    Instant from = time(assignment, "effective_start_at");

    UUID finance = financeStaff();
    UUID january = issue(student, finance, JANUARY, 40);
    UUID february = issue(student, finance, FEB_1, 100);
    UUID march = issue(student, finance, MARCH, 100);
    UUID account = receivingAccount(finance);
    byte[] pdf = bankProof();

    clock.set(paidAt);
    UUID first = submit(student, march, 25);
    UUID second = submit(student, march, 75);
    UUID overpayment = submit(student, february, 120);
    var pending = balances.captureReadReference(paidAt);
    assertThat(rowAt(report(student, pending), march).netReceipts()).isEqualTo(BigInteger.ZERO);
    confirm(finance, account, first, 25, pdf);
    var partial = balances.captureReadReference(paidAt);
    confirm(finance, account, second, 75, pdf);
    confirm(finance, account, overpayment, 120, pdf);
    var paid = balances.captureReadReference(paidAt);

    assertThat(partial.asOf()).isEqualTo(paid.asOf());
    assertThat(partial.ledgerRevision()).isLessThan(paid.ledgerRevision());
    assertThat(rowAt(report(student, partial), march).positiveOutstanding())
        .isEqualTo(BigInteger.valueOf(75));
    var committed = report(student, paid);
    assertThat(rowAt(committed, march).netReceipts()).isEqualTo(BigInteger.valueOf(100));
    assertThat(rowAt(committed, march).positiveOutstanding()).isEqualTo(BigInteger.ZERO);
    assertThat(rowAt(committed, february).credit()).isEqualTo(BigInteger.valueOf(20));
    assertThat(committed.totals().positiveOutstanding()).isEqualTo(BigInteger.valueOf(40));
    assertThat(committed.totals().credit()).isEqualTo(BigInteger.valueOf(20));
    assertThat(
            balances.firstOverdueOn(due.plusDays(1), paid, Optional.empty(), 100).rows().stream()
                .filter(row -> row.studentAccountId().equals(student))
                .map(BalanceRow::invoiceId))
        .containsExactly(january);

    var owing = readiness.evaluate(student, stay, revision, from, departure, paid);
    assertThat(owing.hasPositivePostedDebt()).contains(true);
    assertThat(owing.blockingCategories())
        .contains(ReadinessBlock.POSITIVE_POSTED_BALANCE, ReadinessBlock.UNRESOLVED_FINAL_CHARGES);

    clock.set(paidAt.plusSeconds(60));
    zeroByAdjustment(student, finance, january);
    var current = balances.captureReadReference(clock.instant());
    assertThat(rowAt(report(student, current), january).adjustedCharges())
        .isEqualTo(BigInteger.ZERO);
    assertThat(report(student, current).totals().positiveOutstanding()).isEqualTo(BigInteger.ZERO);
    assertThat(report(student, paid)).isEqualTo(committed);

    var stale = readiness.evaluate(student, stay, revision, from, departure, paid);
    assertThat(stale.hasPositivePostedDebt()).isEmpty();
    assertThat(stale.blockingCategories()).contains(ReadinessBlock.FINANCE_INCOMPLETE);
    var missing = readiness.evaluate(student, stay, revision, from, departure, current);
    assertThat(missing.hasPositivePostedDebt()).contains(false);
    assertThat(missing.blockingCategories())
        .containsExactly(ReadinessBlock.UNRESOLVED_FINAL_CHARGES);
    assertThat(missing.readyFor(revision)).isFalse();

    clock.advance(java.time.Duration.ofSeconds(60));
    noCharge(student, finance, APRIL);
    var fresh = balances.captureReadReference(clock.instant());
    assertThat(
            readiness.evaluate(student, stay, revision, from, departure, fresh).readyFor(revision))
        .isTrue();
  }

  @Test
  @Tag("AC-S2-F16-006-01")
  @Tag("BR-S2-PAY-02")
  void clearanceWaitsForCommittedReceiptAndFinalizesOnThatReference() throws Exception {
    racesFinalizationAgainstReceipt(false);
  }

  @Test
  @Tag("AC-S2-F16-006-01")
  @Tag("BR-S2-PAY-02")
  void clearanceRemainsPendingWhenConcurrentReceiptRollsBack() throws Exception {
    racesFinalizationAgainstReceipt(true);
  }

  private void racesFinalizationAgainstReceipt(boolean rollBack) throws Exception {
    UUID assignment = allocated(room);
    UUID student = studentOf(assignment);
    clock.set(hanoi(MARCH, 9));
    checkIn(assignment, null);
    clock.set(issued);
    UUID clearance = checkOut(assignment, hanoi(MARCH.plusDays(5), 9)).clearance().id();
    UUID finance = financeStaff();
    UUID invoice = issue(student, finance, MARCH, 100);
    noCharge(student, finance, FEB_1);
    UUID account = receivingAccount(finance);
    clock.set(paidAt);
    UUID claim = submit(student, invoice, 100);
    byte[] proof = bankProof();

    clearances.evaluate(student);
    assertThat(clearanceRow(clearance))
        .containsEntry("status", "PENDING")
        .containsEntry("blocks", "[\"POSITIVE_POSTED_BALANCE\"]");

    var posted = new CountDownLatch(1);
    var finish = new CountDownLatch(1);
    try (var executor = Executors.newFixedThreadPool(2)) {
      var payment =
          executor.submit(() ->
              new TransactionTemplate(transactions)
                  .executeWithoutResult(status -> {
                    confirm(finance, account, claim, 100, proof);
                    posted.countDown();
                    await(finish);
                    if (rollBack) status.setRollbackOnly();
                  }));
      try {
        await(posted);
        var evaluation = executor.submit(() -> clearances.evaluate(student));
        LockWaits.awaitWaiters(jdbc, 1);
        assertThat(clearanceRow(clearance)).containsEntry("status", "PENDING");
        assertThat(
                jdbc.queryForObject(
                    "SELECT count(*) FROM finance_payment_claim_decision WHERE claim_id=?",
                    Long.class,
                    claim))
            .isZero();
        finish.countDown();
        payment.get(10, TimeUnit.SECONDS);
        evaluation.get(10, TimeUnit.SECONDS);
      } finally {
        finish.countDown();
      }
    }

    var fresh = balances.captureReadReference(paidAt);
    var finalRow = clearanceRow(clearance);
    assertThat(finalRow).containsEntry("finance_ledger_revision", fresh.ledgerRevision());
    if (rollBack) {
      assertThat(finalRow)
          .containsEntry("status", "PENDING")
          .containsEntry("blocks", "[\"POSITIVE_POSTED_BALANCE\"]");
      assertThat(rowAt(report(student, fresh), invoice).positiveOutstanding())
          .isEqualTo(BigInteger.valueOf(100));
    } else {
      assertThat(finalRow).containsEntry("status", "FINAL").containsEntry("blocks", "[]");
      assertThat(rowAt(report(student, fresh), invoice).positiveOutstanding())
          .isEqualTo(BigInteger.ZERO);
      assertThat(fixtures.auditRows("CLEARANCE_FINALIZED", clearance, "SUCCESS")).hasSize(1);
    }
  }

  private java.util.Map<String, Object> clearanceRow(UUID clearance) {
    return jdbc.queryForMap(
        "SELECT status,finance_ledger_revision,blocking_categories::text AS blocks FROM clearance WHERE id=?",
        clearance);
  }

  private static void await(CountDownLatch latch) {
    try {
      assertThat(latch.await(10, TimeUnit.SECONDS)).isTrue();
    } catch (InterruptedException failure) {
      Thread.currentThread().interrupt();
      throw new AssertionError("Interrupted while coordinating payment and clearance", failure);
    }
  }

  private UUID financeStaff() {
    return new IdentityFixtures(jdbc)
        .staff(
            IdentityFixtures.email("reconcile"),
            "fixture password 1",
            false,
            vn.edu.hust.dmhust.modules.identity.domain.RoleCode.FINANCE_STAFF);
  }

  private BalancePage report(UUID student, BalanceReference reference) {
    var scope =
        new BalanceFilter(
            Optional.of(Set.of(student)),
            Optional.empty(),
            Optional.empty(),
            BalanceFilter.Status.ALL);
    var page = balances.readReportAt(reference, scope, Optional.empty(), 100);
    assertThat(page.complete()).isTrue();
    return page;
  }

  private static BalanceRow rowAt(BalancePage page, UUID invoice) {
    return page.rows().stream()
        .filter(row -> row.invoiceId().equals(invoice))
        .findFirst()
        .orElseThrow();
  }

  private UUID issue(UUID student, UUID finance, LocalDate month, long amount) {
    UUID invoice = UUID.randomUUID();
    UUID roomType =
        jdbc.queryForObject(
            """
            SELECT room_type_id FROM room_type_association WHERE room_id=?
            ORDER BY effective_from DESC LIMIT 1
            """,
            UUID.class,
            room);
    var total = BigInteger.valueOf(amount);
    var line =
        new BillingIssueRecord.Line(
            UUID.randomUUID(),
            room,
            roomType,
            month,
            BillingIssueRecord.Kind.RENT,
            1,
            month.lengthOfMonth(),
            BigDecimal.ONE,
            "{}",
            total,
            "v1",
            "fixture-stay",
            "{}",
            "fixture-rent",
            null,
            null);
    new TransactionTemplate(transactions)
        .executeWithoutResult(status -> {
          lockStudent(student);
          var basis = preview(student, finance, month);
          issueWriter.issue(
              List.of(
                  new BillingIssueRecord(
                      invoice,
                      basis.resultId(),
                      basis.currentRevisionId(),
                      student,
                      month,
                      due,
                      total,
                      List.of(line))),
              List.of(),
              finance,
              clock.instant());
        });
    return invoice;
  }

  private void noCharge(UUID student, UUID finance, LocalDate month) {
    new TransactionTemplate(transactions)
        .executeWithoutResult(status -> {
          lockStudent(student);
          var basis = preview(student, finance, month);
          issueWriter.issue(
              List.of(),
              List.of(
                  new BillingIssueWriteRepository.ZeroResult(
                      basis.resultId(), basis.currentRevisionId(), student, month)),
              finance,
              clock.instant());
        });
  }

  private MonthResultWriteRepository.SavedPreview preview(
      UUID student, UUID finance, LocalDate month) {
    return results.savePreview(
        student, month, "{}", "{\"complete\":true}", null, finance, clock.instant());
  }

  private void lockStudent(UUID student) {
    jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR KEY SHARE", student);
    billing.lock(Set.of(student));
  }

  private UUID receivingAccount(UUID finance) {
    UUID account = UUID.randomUUID();
    var oldAccount =
        jdbc.queryForList(
            "SELECT id FROM finance_receiving_account WHERE bank='MB' AND account_number='0000000301'",
            UUID.class);
    if (!oldAccount.isEmpty()) return oldAccount.getFirst();
    jdbc.update(
        "INSERT INTO finance_receiving_account(id,bank,account_number) VALUES (?, 'MB', '0000000301')",
        account);
    jdbc.update(
        """
        INSERT INTO finance_receiving_instruction_version
          (id, account_id, beneficiary, effective_from, reason, recorded_by, recorded_at)
        VALUES (?, ?, 'Fixture dormitory', ?, 'Receipt reconciliation fixture', ?, ?)
        """,
        UUID.randomUUID(),
        account,
        Timestamp.from(issued),
        finance,
        Timestamp.from(issued));
    return account;
  }

  private UUID submit(UUID student, UUID invoice, long amount) {
    return withRole(
        student,
        RoleCode.STUDENT,
        () ->
            claims
                .submit(
                    UUID.randomUUID(),
                    new Submission(
                        invoice,
                        null,
                        LocalDate.ofInstant(paidAt, VIETNAM),
                        BigInteger.valueOf(amount),
                        "Payment reconciliation"),
                    new Evidence("image/png", PNG))
                .id());
  }

  private void confirm(UUID finance, UUID account, UUID claim, long amount, byte[] pdf) {
    var decision =
        withRole(
            finance,
            RoleCode.FINANCE_STAFF,
            () ->
                receipts.confirm(
                    claim,
                    new ManageReceiptHandler.NewProof(
                        UUID.randomUUID(),
                        null,
                        account,
                        "RECON-" + UUID.randomUUID(),
                        LocalDate.ofInstant(paidAt, VIETNAM),
                        paidAt,
                        "VND",
                        Long.toString(amount)),
                    pdf));
    assertThat(decision.claim().status()).isEqualTo(Status.CONFIRMED);
  }

  private static <T> T withRole(UUID account, RoleCode role, Supplier<T> action) {
    SecurityContextHolder.getContext()
        .setAuthentication(
            new DmsAuthentication(
                new CurrentAccount(
                    account,
                    UUID.randomUUID(),
                    role == RoleCode.STUDENT ? Classification.STUDENT : Classification.STAFF,
                    Set.of(role),
                    false)));
    try {
      return action.get();
    } finally {
      SecurityContextHolder.clearContext();
    }
  }

  private static byte[] bankProof() throws Exception {
    try (var document = new PDDocument();
        var output = new ByteArrayOutputStream()) {
      document.addPage(new PDPage());
      document.save(output);
      return output.toByteArray();
    }
  }

  private void zeroByAdjustment(UUID student, UUID finance, UUID invoice) {
    var at = clock.instant();
    new TransactionTemplate(transactions)
        .executeWithoutResult(status -> {
          lockStudent(student);
          jdbc.queryForList("SELECT id FROM finance_invoice WHERE id=? FOR UPDATE", invoice);
          UUID extract = UUID.randomUUID();
          UUID origin = UUID.randomUUID();
          evidence.store(
              FinanceEvidence.create(
                  extract,
                  FinanceEvidence.Kind.CORRECTION,
                  "text/plain",
                  "Verified correction fixture".getBytes(StandardCharsets.UTF_8),
                  finance,
                  at));
          origins.insert(
              new SourceCorrection(
                  origin,
                  "SYNTHETIC_TARGET",
                  invoice,
                  "1",
                  "2",
                  extract,
                  "Verified charge origin",
                  finance,
                  at));
          UUID adjustment = UUID.randomUUID();
          var amount = BigInteger.valueOf(40);
          var posted =
              publication.publish(
                  List.of(
                      new PublicationWriteRepository.Posting(
                          UUID.randomUUID(),
                          invoice,
                          PublicationWriteRepository.Kind.ADJUSTMENT,
                          amount.negate(),
                          adjustment,
                          finance)),
                  List.of(),
                  at);
          adjustments.insert(
              new ChargeAdjustment(
                  adjustment,
                  invoice,
                  amount.negate(),
                  "Corrected charge",
                  finance,
                  posted.postedAt(),
                  JANUARY,
                  origin,
                  posted.revision()),
              amount);
        });
  }
}
