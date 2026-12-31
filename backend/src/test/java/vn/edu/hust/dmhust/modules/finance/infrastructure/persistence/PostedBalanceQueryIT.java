package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.application.port.read.InvoiceSnapshotReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.*;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.*;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;
import vn.edu.hust.dmhust.modules.finance.support.PaymentActionTestRows;
import vn.edu.hust.dmhust.modules.finance.support.VerifiedReceiptFixtures;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.support.SharedPostgres;

/** Synthetic posted ledger facts test C's producer; these are not an F16 receipt adapter. */
class PostedBalanceQueryIT {
  private UUID actualReadingCorrection(Fixture f, Instant when) {
    return f.tx.execute(s -> {
      var named = new NamedParameterJdbcTemplate(f.jdbc);
      UUID meter = UUID.randomUUID(), source = UUID.randomUUID(), proof = UUID.randomUUID();
      var evidence = new EvidenceWriteRepositoryAdapter(named);
      evidence.store(
          FinanceEvidence.create(
              source,
              FinanceEvidence.Kind.READING_SOURCE,
              "text/csv",
              ("meterId,observedAt,registerValue,unit,evidenceReference\n"
                      + meter
                      + ","
                      + ISSUE
                      + ",1,m3,"
                      + source
                      + "\n")
                  .getBytes(StandardCharsets.UTF_8),
              f.student,
              ISSUE));
      evidence.store(
          FinanceEvidence.create(
              proof,
              FinanceEvidence.Kind.CORRECTION,
              "text/plain",
              "Synthetic actual reading correction from1 to2".getBytes(StandardCharsets.UTF_8),
              f.student,
              when));
      new MeterWriteRepositoryAdapter(named)
          .insert(
              vn.edu.hust.dmhust.modules.finance.domain.Meter.create(
                  meter,
                  vn.edu.hust.dmhust.modules.finance.domain.Meter.Utility.WATER,
                  "m3",
                  meter.toString(),
                  new java.math.BigDecimal("100")));
      new MeterAssignmentWriteRepositoryAdapter(named)
          .insert(
              UUID.randomUUID(),
              new vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy.Assignment(
                  meter,
                  f.room,
                  vn.edu.hust.dmhust.modules.finance.domain.Meter.Utility.WATER,
                  ISSUE.minusSeconds(1),
                  null),
              source,
              f.student,
              ISSUE);
      var readings = new ReadingWriteRepositoryAdapter(named);
      var before =
          new vn.edu.hust.dmhust.modules.finance.domain.MeterReadingPolicy.Reading(
              meter, ISSUE, java.math.BigDecimal.ONE, "m3");
      var reading =
          readings
              .insertAll(
                  List.of(
                      new vn.edu.hust.dmhust.modules.finance.domain.repository.write
                          .ReadingWriteRepository.AcceptedReading(
                          before, source, f.student, ISSUE)))
              .getFirst();
      var origin =
          new vn.edu.hust.dmhust.modules.finance.domain.SourceCorrection(
              UUID.randomUUID(),
              "READING",
              reading,
              "1",
              "2",
              proof,
              "Synthetic observed reading correction",
              f.student,
              when);
      new SourceCorrectionWriteRepositoryAdapter(named).insert(origin);
      readings.correct(
          reading,
          1,
          new vn.edu.hust.dmhust.modules.finance.domain.MeterReadingPolicy.Reading(
              meter, ISSUE, new java.math.BigDecimal("2"), "m3"),
          origin);
      return origin.id();
    });
  }

  private void adjustmentGuards(Fixture f, UUID invoice) {
    f.jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR KEY SHARE", f.student);
    new FinanceBillingGuardAdapter(new NamedParameterJdbcTemplate(f.jdbc)).lock(Set.of(f.student));
    var named = new NamedParameterJdbcTemplate(f.jdbc);
    var identity = new InvoiceReadRepositoryAdapter(named).identify(invoice).orElseThrow();
    new InvoiceWriteRepositoryAdapter(named).lock(Set.of(identity));
  }

  private void persistAdjustment(Fixture f, UUID invoice, UUID origin, BigInteger expected) {
    adjustmentGuards(f, invoice);
    UUID id = UUID.randomUUID();
    var publication =
        f.publisher.publish(List.of(posting(f, invoice, Kind.ADJUSTMENT, 20, id)), List.of(), LATE);
    new AdjustmentWriteRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc))
        .insert(
            new vn.edu.hust.dmhust.modules.finance.domain.ChargeAdjustment(
                id,
                invoice,
                BigInteger.valueOf(20),
                "Synthetic charge correction",
                f.student,
                publication.postedAt(),
                LocalDate.of(2026, 11, 1),
                origin,
                publication.revision()),
            expected);
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("BR-RT-03")
  void actualAdjustmentWriterRollsBackPostingAndConcurrentDuplicateWithoutRewritingOriginal()
      throws Exception {
    var f = fixture();
    var invoice = original(f, f.student, 11, ISSUE, true);
    var named = new NamedParameterJdbcTemplate(f.jdbc);
    var identities = new InvoiceReadRepositoryAdapter(named);
    var identity = identities.identify(invoice).orElseThrow();
    assertThat(identity.studentAccountId()).isEqualTo(f.student);
    assertThat(identity.billingMonth()).isEqualTo(LocalDate.of(2026, 11, 1));
    assertThat(identities.identify(UUID.randomUUID())).isEmpty();
    var guard = new InvoiceWriteRepositoryAdapter(named);
    for (var wrong :
        List.of(
            new vn.edu.hust.dmhust.modules.finance.domain.InvoiceIdentity(
                invoice, UUID.randomUUID(), identity.billingMonth()),
            new vn.edu.hust.dmhust.modules.finance.domain.InvoiceIdentity(
                invoice, f.student, identity.billingMonth().plusMonths(1)),
            new vn.edu.hust.dmhust.modules.finance.domain.InvoiceIdentity(
                UUID.randomUUID(), f.student, identity.billingMonth())))
      assertThatIllegalArgumentException()
          .isThrownBy(() ->
              f.tx.executeWithoutResult(s -> {
                adjustmentGuards(f, invoice);
                guard.lock(Set.of(wrong));
              }));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            f.tx.executeWithoutResult(s -> {
              adjustmentGuards(f, invoice);
              guard.lock(
                  Set.of(
                      identity,
                      new vn.edu.hust.dmhust.modules.finance.domain.InvoiceIdentity(
                          invoice, UUID.randomUUID(), identity.billingMonth())));
            }));
    var origin = actualReadingCorrection(f, LATE);
    var write = new AdjustmentWriteRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            f.tx.executeWithoutResult(s ->
                write.insert(
                    new vn.edu.hust.dmhust.modules.finance.domain.ChargeAdjustment(
                        UUID.randomUUID(),
                        invoice,
                        BigInteger.valueOf(20),
                        "No matching ledger",
                        f.student,
                        LATE,
                        LocalDate.of(2026, 11, 1),
                        origin,
                        2),
                    BigInteger.valueOf(100))));
    assertThatIllegalStateException()
        .isThrownBy(() ->
            f.tx.executeWithoutResult(s -> {
              persistAdjustment(f, invoice, origin, BigInteger.valueOf(100));
              throw new IllegalStateException(
                  "Synthetic failure after actual adjustment and ledger");
            }));
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_adjustment", Integer.class))
        .isZero();
    assertThat(
            f.jdbc.queryForObject(
                "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class))
        .isEqualTo(1);
    var holding = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    var started = new CountDownLatch(1);
    try (var executor = Executors.newFixedThreadPool(2)) {
      var first =
          executor.submit(() ->
              f.tx.executeWithoutResult(s -> {
                persistAdjustment(f, invoice, origin, BigInteger.valueOf(100));
                holding.countDown();
                try {
                  if (!release.await(10, TimeUnit.SECONDS))
                    throw new IllegalStateException("Test release timeout");
                } catch (InterruptedException interrupted) {
                  Thread.currentThread().interrupt();
                  throw new IllegalStateException(interrupted);
                }
              }));
      try {
        assertThat(holding.await(10, TimeUnit.SECONDS)).isTrue();
        var second =
            executor.submit(() -> {
              started.countDown();
              try {
                f.tx.executeWithoutResult(
                    s -> persistAdjustment(f, invoice, origin, BigInteger.valueOf(100)));
                return true;
              } catch (IllegalArgumentException stale) {
                return false;
              }
            });
        assertThat(started.await(10, TimeUnit.SECONDS)).isTrue();
        assertThatThrownBy(() -> second.get(200, TimeUnit.MILLISECONDS))
            .isInstanceOf(TimeoutException.class);
        release.countDown();
        first.get(10, TimeUnit.SECONDS);
        assertThat(second.get(10, TimeUnit.SECONDS)).isFalse();
      } finally {
        release.countDown();
      }
    }
    assertThatExceptionOfType(org.springframework.dao.DataIntegrityViolationException.class)
        .isThrownBy(() ->
            f.tx.executeWithoutResult(
                s -> persistAdjustment(f, invoice, origin, BigInteger.valueOf(120))));
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_adjustment", Integer.class))
        .isOne();
    assertThat(
            f.jdbc.queryForObject(
                "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class))
        .isEqualTo(2);
    var page =
        read(f, f.query.captureReadReference(NOW), BalanceFilter.all(), Optional.empty(), 100);
    assertThat(page.complete()).isTrue();
    assertThat(page.totals().positiveOutstanding()).isEqualTo(BigInteger.valueOf(120));
    assertThat(page.rows()).extracting(BalanceRow::dueDate).containsExactly(DUE);
    assertThat(
            f.jdbc.queryForObject(
                "SELECT original_total FROM finance_invoice WHERE id=?", BigInteger.class, invoice))
        .isEqualTo(BigInteger.valueOf(100));
    assertThatExceptionOfType(org.springframework.dao.DataIntegrityViolationException.class)
        .isThrownBy(() ->
            f.tx.executeWithoutResult(s ->
                f.jdbc.update(
                    "UPDATE finance_adjustment SET reason='Rewrite' WHERE invoice_id=?", invoice)));
    var adjustments = new AdjustmentReadRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc));
    var history = adjustments.history(invoice, 0, 1).orElseThrow();
    assertThat(history.total()).isEqualTo(1);
    var stored = history.adjustments().getFirst();
    assertThat(stored.invoiceId()).isEqualTo(invoice);
    assertThat(stored.sourceCorrectionId()).isEqualTo(origin);
    assertThat(stored.amount()).isEqualTo(BigInteger.valueOf(20));
    assertThat(adjustments.find(stored.id())).contains(stored);
    assertThat(adjustments.origin(invoice, origin)).contains(stored);
    assertThat(adjustments.origin(UUID.randomUUID(), origin)).isEmpty();
    assertThat(adjustments.find(UUID.randomUUID())).isEmpty();
    assertThat(adjustments.history(UUID.randomUUID(), 0, 20)).isEmpty();
    var beyond = adjustments.history(invoice, Integer.MAX_VALUE, 100).orElseThrow();
    assertThat(beyond.total()).isEqualTo(1);
    assertThat(beyond.adjustments()).isEmpty();
    assertThatThrownBy(() -> history.adjustments().clear())
        .isInstanceOf(UnsupportedOperationException.class);
    f.tx.executeWithoutResult(s -> {
      var damagedInvoice = original(f, f.student, 10, LATE.plusSeconds(1), true);
      var damaged = UUID.randomUUID();
      // Explicit damaged stored-row fixture; no production writer/fake publication is supplied.
      f.jdbc.update(
          "INSERT INTO finance_adjustment(id,invoice_id,amount,reason,actor,posted_at,service_period,source_correction_identity,ledger_revision) VALUES (?,?,5,'Synthetic missing publication',?,?,?,?,999999)",
          damaged,
          damagedInvoice,
          f.student,
          Timestamp.from(NOW),
          LocalDate.of(2026, 10, 1),
          origin);
      assertThatIllegalStateException().isThrownBy(() -> adjustments.find(damaged));
      assertThatIllegalStateException()
          .isThrownBy(() -> adjustments.origin(damagedInvoice, origin));
      assertThatIllegalStateException()
          .isThrownBy(() -> adjustments.history(damagedInvoice, Integer.MAX_VALUE, 100));
      s.setRollbackOnly();
    });
    f.tx.setReadOnly(true);
    f.tx.executeWithoutResult(s -> {
      assertThat(adjustments.find(stored.id())).contains(stored);
      assertThat(adjustments.history(invoice, 0, 20).orElseThrow().adjustments())
          .containsExactly(stored);
    });
  }

  private static final Instant ISSUE = Instant.parse("2026-12-01T00:00:00Z");
  private static final Instant LATE = ISSUE.plusSeconds(86400);
  private static final Instant NOW = Instant.parse("2026-12-09T00:00:00Z");
  private static final LocalDate DUE = LocalDate.of(2026, 12, 3);

  @Test
  @Tag("AC-S2-F16-006-01")
  @Tag("AC-S2-F15-008-01")
  @Tag("AC-S2-F15-008-02")
  @Tag("AC-S2-F15-008-03")
  @Tag("BR-S2-PAY-02")
  void postedDebtAndCreditsStayOnTheirInvoiceAndHistoricalCutsIgnoreLateServiceCorrections()
      throws Exception {
    var f = fixture();
    UUID first = original(f, f.student, 10, ISSUE, true);
    UUID second = original(f, f.student, 11, ISSUE, true);
    var before = f.query.captureReadReference(ISSUE);
    // A synthetic already-posted receipt, not a pending claim or an F16 production integration.
    post(f, second, Kind.RECEIPT, -300, UUID.randomUUID(), LATE);
    adjustment(f, first, 20, LATE.plusSeconds(1), true);
    var current = f.query.captureReadReference(NOW);
    var page = read(f, current, BalanceFilter.all(), Optional.empty(), 100);
    assertThat(page.complete()).isTrue();
    assertThat(page.totals().positiveOutstanding()).isEqualTo(BigInteger.valueOf(120));
    assertThat(page.totals().credit()).isEqualTo(BigInteger.valueOf(200));
    assertThat(page.rows()).extracting(BalanceRow::dueDate).containsOnly(DUE);
    assertThat(
            read(f, before, BalanceFilter.all(), Optional.empty(), 100)
                .totals()
                .positiveOutstanding())
        .isEqualTo(BigInteger.valueOf(200));
    var timeOnlyCut = new BalanceReference(ISSUE, current.ledgerRevision());
    assertThat(
            read(f, timeOnlyCut, BalanceFilter.all(), Optional.empty(), 100)
                .totals()
                .netAdjustments())
        .isZero();
    assertThat(f.query.dueOn(DUE, current, Optional.empty(), 100).rows())
        .extracting(BalanceRow::invoiceId)
        .containsExactly(first);
    assertThat(f.query.firstOverdueOn(DUE.plusDays(1), current, Optional.empty(), 100).rows())
        .extracting(BalanceRow::invoiceId)
        .containsExactly(first);
    assertThat(f.query.firstOverdueOn(DUE, current, Optional.empty(), 100).rows()).isEmpty();
    post(f, second, Kind.REVERSAL, 250, UUID.randomUUID(), LATE.plusSeconds(2));
    assertThat(read(f, current, BalanceFilter.all(), Optional.empty(), 100).totals().credit())
        .isEqualTo(BigInteger.valueOf(200));
    assertThat(
            read(f, f.query.captureReadReference(NOW), BalanceFilter.all(), Optional.empty(), 100)
                .totals()
                .positiveOutstanding())
        .isEqualTo(BigInteger.valueOf(170));
  }

  @Test
  @Tag("AC-S2-F15-008-04")
  @Tag("AC-S2-F15-008-05")
  void pageTotalsCoverWholeFilteredSetAndEmptyScopeCannotExpandToAllStudents() throws Exception {
    var f = fixture();
    UUID unsignedFirst = UUID.fromString("00000000-0000-0000-0000-000000000001");
    UUID unsignedLast = UUID.fromString("ffffffff-ffff-ffff-ffff-ffffffffffff");
    student(f.jdbc, unsignedFirst);
    student(f.jdbc, unsignedLast);
    UUID last = original(f, unsignedLast, 11, ISSUE, true);
    UUID first = original(f, unsignedFirst, 11, ISSUE, true);
    UUID excluded = original(f, f.student, 10, ISSUE, true);
    var ref = f.query.captureReadReference(NOW);
    var filter =
        new BalanceFilter(
            Optional.of(Set.of(unsignedFirst, unsignedLast)),
            Optional.of(LocalDate.of(2026, 11, 1)),
            Optional.of(LocalDate.of(2026, 11, 1)),
            BalanceFilter.Status.ALL);
    var page1 = read(f, ref, filter, Optional.empty(), 1);
    var page2 = read(f, ref, filter, page1.nextKey(), 1);
    assertThat(page1.rows()).extracting(BalanceRow::invoiceId).containsExactly(first);
    assertThat(page2.rows()).extracting(BalanceRow::invoiceId).containsExactly(last);
    assertThat(page1.rows().getFirst().key().compareTo(page2.rows().getFirst().key())).isNegative();
    assertThat(page2.nextKey()).isEmpty();
    assertThat(page1.totals()).isEqualTo(page2.totals());
    assertThat(page1.totals().invoiceCount()).isEqualTo(2);
    assertThat(page1.totals().positiveOutstanding()).isEqualTo(BigInteger.valueOf(200));
    assertThat(f.query.readReportAt(ref, filter, Optional.empty(), 15000).totals())
        .isEqualTo(page1.totals());
    var none =
        new BalanceFilter(
            Optional.of(Set.of()), Optional.empty(), Optional.empty(), BalanceFilter.Status.ALL);
    var empty = read(f, ref, none, Optional.empty(), 100);
    assertThat(empty.complete()).isTrue();
    assertThat(empty.rows()).isEmpty();
    assertThat(empty.totals().positiveOutstanding()).isZero();
    var excludedKey =
        read(f, ref, BalanceFilter.all(), Optional.empty(), 100).rows().stream()
            .filter(r -> r.invoiceId().equals(excluded))
            .findFirst()
            .orElseThrow()
            .key();
    assertThatIllegalArgumentException()
        .isThrownBy(() -> read(f, ref, filter, Optional.of(excludedKey), 1));
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  @Tag("AC-S2-F15-008-04")
  void missingOrUnreconciledSourceRemainsIncompleteEvenWhenStatusFilterWouldHideIt()
      throws Exception {
    var f = fixture();
    original(f, f.student, 10, ISSUE, true);
    UUID missingLines = original(f, f.student, 11, ISSUE, false);
    UUID missingOriginal = invoice(f, f.student, 9, ISSUE, 1, true);
    var credits =
        new BalanceFilter(
            Optional.empty(), Optional.empty(), Optional.empty(), BalanceFilter.Status.CREDIT);
    var page = read(f, f.query.captureReadReference(NOW), credits, Optional.empty(), 100);
    assertThat(page.rows())
        .extracting(BalanceRow::invoiceId)
        .containsExactly(missingOriginal, missingLines);
    assertThat(page.complete()).isFalse();
    assertThat(page.completenessReasons()).contains(Coverage.SourceProblem.MISSING);
    assertThat(page.totals().positiveOutstanding()).isNull();
    assertThat(page.rows())
        .allSatisfy(r -> {
          assertThat(r.complete()).isFalse();
          assertThat(r.positiveOutstanding()).isNull();
          assertThat(r.credit()).isNull();
        });
    var all =
        read(f, f.query.captureReadReference(NOW), BalanceFilter.all(), Optional.empty(), 100);
    assertThat(all.totals().knownAmounts().positiveOutstanding())
        .isEqualTo(BigInteger.valueOf(100));
    assertThat(all.totals().positiveOutstanding()).isNull();
    // Publication beyond the committed fence must never become an apparently complete empty set.
    invoice(f, f.student, 8, ISSUE, 1000, true);
    assertThat(
            read(f, f.query.captureReadReference(NOW), BalanceFilter.all(), Optional.empty(), 100)
                .completenessReasons())
        .contains(Coverage.SourceProblem.INCONSISTENT);
  }

  @Test
  @Tag("AC-S2-F16-006-01")
  @Tag("BR-S2-PAY-02")
  void orphanReceiptCannotReduceAuthoritativeDebt() throws Exception {
    var f = fixture();
    UUID invoice = original(f, f.student, 11, ISSUE, true);
    f.tx.executeWithoutResult(status -> {
      lock(f, invoice);
      f.publisher.publish(
          List.of(posting(f, invoice, Kind.RECEIPT, -1, UUID.randomUUID())), List.of(), LATE);
    });
    var cut = f.query.captureReadReference(NOW);
    var page = read(f, cut, BalanceFilter.all(), Optional.empty(), 100);
    assertThat(page.complete()).isFalse();
    assertThat(page.rows().getFirst().completenessReasons())
        .contains(Coverage.SourceProblem.INCONSISTENT);
    assertThat(page.rows().getFirst().positiveOutstanding()).isNull();
  }

  @Test
  @Tag("AC-S2-F16-006-01")
  @Tag("BR-S2-PAY-02")
  void retainedActionWithoutLedgerLegInvalidatesOnlyTheAffectedCut() throws Exception {
    var f = fixture();
    UUID invoice = original(f, f.student, 11, ISSUE, true);
    postVerified(f, invoice, Kind.RECEIPT, -1, LATE);
    var prior = f.query.captureReadReference(NOW);
    UUID other = original(f, f.student, 10, LATE.plusSeconds(1), true);
    var later = f.query.captureReadReference(NOW);
    f.jdbc.update(
        """
        INSERT INTO finance_payment_posting_action
          (id,receipt_id,claim_id,source_invoice_id,kind,amount_vnd,expected_receipt_revision,actor_id,
           ledger_revision,posted_at,corrects_action_id,reason)
        SELECT ?,receipt_id,claim_id,invoice_id,'REVERSE',amount_vnd,id::text,actor_id,?,?,id,
          'Synthetic missing leg'
        FROM finance_payment_posting_action WHERE invoice_id=? AND kind='CONFIRM'
        """,
        UUID.randomUUID(),
        later.ledgerRevision(),
        Timestamp.from(LATE.plusSeconds(1)),
        invoice);
    assertThat(read(f, prior, BalanceFilter.all(), Optional.empty(), 100).complete()).isTrue();
    var page = read(f, later, BalanceFilter.all(), Optional.empty(), 100);
    assertThat(page.complete()).isFalse();
    assertThat(page.rows())
        .filteredOn(row -> row.invoiceId().equals(invoice))
        .singleElement()
        .satisfies(row ->
            assertThat(row.completenessReasons()).contains(Coverage.SourceProblem.INCONSISTENT));
    assertThat(page.rows())
        .filteredOn(row -> row.invoiceId().equals(other))
        .singleElement()
        .satisfies(row -> assertThat(row.complete()).isTrue());
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  @Tag("AC-S2-F15-008-04")
  void orphanAdjustmentAndOverReversalCannotBeReportedAsReconciledDebt() throws Exception {
    var f = fixture();
    UUID invoice = original(f, f.student, 11, ISSUE, true);
    post(f, invoice, Kind.ADJUSTMENT, 10, UUID.randomUUID(), LATE);
    var page =
        read(f, f.query.captureReadReference(NOW), BalanceFilter.all(), Optional.empty(), 100);
    assertThat(page.complete()).isFalse();
    assertThat(page.rows().getFirst().knownAmounts().netAdjustments()).isEqualTo(BigInteger.TEN);
    assertThat(page.rows().getFirst().completenessReasons())
        .contains(Coverage.SourceProblem.INCONSISTENT);
    UUID second = original(f, f.student, 10, LATE.plusSeconds(1), true);
    post(f, second, Kind.REVERSAL, 1, UUID.randomUUID(), LATE.plusSeconds(2));
    assertThat(
            read(
                    f,
                    f.query.captureReadReference(NOW),
                    BalanceFilter.outstanding(),
                    Optional.empty(),
                    100)
                .rows())
        .allSatisfy(r -> assertThat(r.complete()).isFalse());
    UUID sourceWithoutPosting = original(f, f.student, 9, LATE.plusSeconds(3), true);
    adjustment(f, sourceWithoutPosting, 20, LATE.plusSeconds(3), false);
    var sourceFailure =
        read(f, f.query.captureReadReference(NOW), BalanceFilter.all(), Optional.empty(), 100);
    assertThat(sourceFailure.rows())
        .filteredOn(r -> r.invoiceId().equals(sourceWithoutPosting))
        .singleElement()
        .satisfies(r -> {
          assertThat(r.complete()).isFalse();
          assertThat(r.completenessReasons()).contains(Coverage.SourceProblem.INCONSISTENT);
          assertThat(r.positiveOutstanding()).isNull();
        });
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  @Tag("AC-S2-F15-008-04")
  void readersDoNotWaitForPublisherAndPinnedCutSurvivesReceiptCommit() throws Exception {
    var f = fixture();
    UUID invoice = original(f, f.student, 11, ISSUE, true);
    var pinned = f.query.captureReadReference(NOW);
    var held = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      try {
        var writer =
            pool.submit(() ->
                f.tx.executeWithoutResult(s -> {
                  lock(f, invoice);
                  f.publisher.publish(
                      List.of(posting(f, invoice, Kind.RECEIPT, -100, UUID.randomUUID())),
                      List.of(),
                      LATE);
                  PaymentActionTestRows.mirrorLedger(f.jdbc, invoice);
                  held.countDown();
                  try {
                    if (!release.await(15, TimeUnit.SECONDS))
                      throw new IllegalStateException("Release timed out");
                  } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                  }
                }));
        assertThat(held.await(10, TimeUnit.SECONDS)).isTrue();
        var reader =
            pool.submit(() ->
                read(
                    f,
                    f.query.captureReadReference(NOW),
                    BalanceFilter.all(),
                    Optional.empty(),
                    100));
        assertThat(reader.get(5, TimeUnit.SECONDS).totals().positiveOutstanding())
            .isEqualTo(BigInteger.valueOf(100));
        release.countDown();
        writer.get(10, TimeUnit.SECONDS);
        assertThat(
                read(f, pinned, BalanceFilter.all(), Optional.empty(), 100)
                    .totals()
                    .positiveOutstanding())
            .isEqualTo(BigInteger.valueOf(100));
        var ro = new TransactionTemplate(f.tx.getTransactionManager());
        ro.setReadOnly(true);
        assertThat(
                ro.execute(s ->
                        read(
                            f,
                            f.query.captureReadReference(NOW),
                            BalanceFilter.all(),
                            Optional.empty(),
                            100))
                    .totals()
                    .positiveOutstanding())
            .isZero();
      } finally {
        release.countDown();
      }
    }
  }

  @Test
  @Tag("AC-S2-F15-006-03")
  @Tag("AC-S2-F15-008-03")
  void invoiceIdentityCannotMoveToAnotherStudentOrMonthAndTimestampCaptureFloorsToMicros()
      throws Exception {
    var f = fixture();
    var postedAt = ISSUE.plusNanos(1000);
    UUID invoice = original(f, f.student, 11, postedAt, true);
    var ref = f.query.captureReadReference(ISSUE.plusNanos(999));
    assertThat(ref.asOf()).isEqualTo(ISSUE);
    assertThat(read(f, ref, BalanceFilter.all(), Optional.empty(), 100).rows()).isEmpty();
    assertThat(
            read(
                    f,
                    f.query.captureReadReference(postedAt),
                    BalanceFilter.all(),
                    Optional.empty(),
                    100)
                .rows())
        .hasSize(1);
    UUID other = UUID.randomUUID();
    student(f.jdbc, other);
    for (String sql :
        List.of(
            "UPDATE finance_month_result SET billing_month='2026-10-01'",
            "UPDATE finance_month_result SET student_account_id='" + other + "'")) {
      assertThatThrownBy(() -> f.jdbc.update(sql))
          .rootCause()
          .isInstanceOf(java.sql.SQLException.class)
          .extracting("SQLState")
          .isEqualTo("23514");
    }
    assertThat(
            read(f, f.query.captureReadReference(NOW), BalanceFilter.all(), Optional.empty(), 100)
                .rows())
        .extracting(BalanceRow::invoiceId)
        .containsExactly(invoice);
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            read(f, new BalanceReference(NOW, 999), BalanceFilter.all(), Optional.empty(), 100));
  }

  @Test
  @Tag("AC-S2-F15-008-01")
  @Tag("AC-S2-F15-008-03")
  @Tag("BR-S2-PAY-02")
  void reminderRowsMatchFullBalanceQueryAcrossAdjustedUnpostedAndIncompleteInvoices()
      throws Exception {
    var f = fixture();
    // All invoices in this fixture share DUE.
    original(f, f.student, 12, ISSUE, true); // unpaid (100)
    UUID partial = original(f, f.student, 11, ISSUE, true);
    post(f, partial, Kind.RECEIPT, -40, UUID.randomUUID(), LATE); // partial (60)
    UUID paid = original(f, f.student, 10, ISSUE, true);
    post(f, paid, Kind.RECEIPT, -100, UUID.randomUUID(), LATE); // settled (0)
    UUID credit = original(f, f.student, 9, ISSUE, true);
    post(f, credit, Kind.RECEIPT, -150, UUID.randomUUID(), LATE); // credit (50)
    UUID adjusted = original(f, f.student, 8, ISSUE, true);
    adjustment(f, adjusted, 25, LATE, true); // adjusted (125)
    UUID unposted = original(f, f.student, 7, ISSUE, true);
    adjustment(f, unposted, 20, LATE, false); // unposted adjustment -> INCONSISTENT
    UUID orphan = original(f, f.student, 6, ISSUE, true);
    post(f, orphan, Kind.ADJUSTMENT, 15, UUID.randomUUID(), LATE); // orphan -> INCONSISTENT
    UUID missingLines = original(f, f.student, 5, ISSUE, false); // missing lines -> MISSING
    UUID mismatchedAdj = original(f, f.student, 4, ISSUE, true);
    adjustment(f, mismatchedAdj, 10, LATE, true);
    // Corrupt ledger event actor/amount match via an extra mismatched adjustment event on another
    // invoice.
    UUID badAdjInvoice = original(f, f.student, 3, ISSUE, true);
    var badId = UUID.randomUUID();
    f.tx.executeWithoutResult(s -> {
      UUID evidence = UUID.randomUUID(), correction = UUID.randomUUID();
      new EvidenceWriteRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc))
          .store(
              FinanceEvidence.create(
                  evidence,
                  FinanceEvidence.Kind.CORRECTION,
                  "text/plain",
                  "Synthetic mismatched adjustment evidence".getBytes(StandardCharsets.UTF_8),
                  f.student,
                  LATE));
      f.jdbc.update(
          "INSERT INTO finance_source_correction(id,source_kind,source_id,previous_revision,corrected_revision,evidence_reference,reason,actor_id,recorded_at) VALUES (?,'READING',?,'1','2',?,'Synthetic mismatch',?,?)",
          correction,
          UUID.randomUUID(),
          evidence,
          f.student,
          Timestamp.from(LATE));
      lock(f, badAdjInvoice);
      var p =
          f.publisher.publish(
              List.of(posting(f, badAdjInvoice, Kind.ADJUSTMENT, 30, badId)), List.of(), LATE);
      f.jdbc.update(
          "INSERT INTO finance_adjustment(id,invoice_id,amount,reason,actor,posted_at,service_period,source_correction_identity,ledger_revision) VALUES (?,?,31,'Synthetic amount mismatch',?,?,'2026-03-01',?,?)",
          badId,
          badAdjInvoice,
          f.student,
          Timestamp.from(p.postedAt()),
          correction,
          p.revision());
    });

    var ref = f.query.captureReadReference(NOW);
    var expected = f.query.dueOn(DUE, ref, Optional.empty(), 100);
    var expectedOverdue = f.query.firstOverdueOn(DUE.plusDays(1), ref, Optional.empty(), 100);
    var actual = f.query.dueRowsOn(DUE, ref, Optional.empty(), 5000);
    var actualOverdue = f.query.firstOverdueRowsOn(DUE.plusDays(1), ref, Optional.empty(), 5000);

    assertThat(actual.rows()).isEqualTo(expected.rows());
    assertThat(actual.nextKey()).isEmpty();
    assertThat(actualOverdue.rows()).isEqualTo(expectedOverdue.rows());
    assertThat(f.query.firstOverdueRowsOn(DUE, ref, Optional.empty(), 5000).rows()).isEmpty();
    // Multi-page keyset traversal matches single-page slice exactly.
    var paged = new ArrayList<BalanceRow>();
    Optional<InvoiceKey> after = Optional.empty();
    do {
      var slice = f.query.dueRowsOn(DUE, ref, after, 2);
      paged.addAll(slice.rows());
      after = slice.nextKey();
    } while (after.isPresent());
    assertThat(paged).isEqualTo(expected.rows());
    // Explicit checks for incomplete/adjusted/partial rows.
    assertThat(actual.rows())
        .filteredOn(r -> r.invoiceId().equals(adjusted))
        .singleElement()
        .satisfies(r -> {
          assertThat(r.complete()).isTrue();
          assertThat(r.positiveOutstanding()).isEqualTo(BigInteger.valueOf(125));
        });
    assertThat(actual.rows())
        .filteredOn(r -> r.invoiceId().equals(partial))
        .singleElement()
        .satisfies(r -> {
          assertThat(r.complete()).isTrue();
          assertThat(r.positiveOutstanding()).isEqualTo(BigInteger.valueOf(60));
        });
    assertThat(actual.rows())
        .filteredOn(r -> Set.of(unposted, orphan, badAdjInvoice).contains(r.invoiceId()))
        .hasSize(3)
        .allSatisfy(r -> {
          assertThat(r.complete()).isFalse();
          assertThat(r.completenessReasons()).contains(Coverage.SourceProblem.INCONSISTENT);
          assertThat(r.positiveOutstanding()).isNull();
        });
    assertThat(actual.rows())
        .filteredOn(r -> r.invoiceId().equals(missingLines))
        .singleElement()
        .satisfies(r -> {
          assertThat(r.complete()).isFalse();
          assertThat(r.completenessReasons()).contains(Coverage.SourceProblem.MISSING);
        });
    assertThat(actual.rows()).extracting(BalanceRow::invoiceId).doesNotContain(paid, credit);
    assertThat(actual.rows())
        .filteredOn(r -> r.invoiceId().equals(mismatchedAdj))
        .singleElement()
        .satisfies(r -> {
          assertThat(r.complete()).isTrue();
          assertThat(r.positiveOutstanding()).isEqualTo(BigInteger.valueOf(110));
        });
    // Reference beyond committed fence is still rejected.
    assertThatIllegalArgumentException()
        .isThrownBy(
            () -> f.query.dueRowsOn(DUE, new BalanceReference(NOW, 999), Optional.empty(), 10));
  }

  private record Fixture(
      JdbcTemplate jdbc,
      TransactionTemplate tx,
      UUID student,
      UUID room,
      UUID roomType,
      PostedBalanceQuery query,
      PublicationWriteRepositoryAdapter publisher) {}

  private Fixture fixture() throws Exception {
    var ds =
        new DriverManagerDataSource(
            FinanceSchemaFixtureSupport.database(),
            SharedPostgres.CONTAINER.getUsername(),
            SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    UUID student = UUID.randomUUID();
    student(jdbc, student);
    var housing = new HousingFixtures(jdbc);
    var type =
        housing.roomType(
            "Synthetic balance " + student, 1, 100, "ACTIVE", LocalDate.of(2026, 1, 1));
    UUID room = housing.room(housing.building(1), "101", type, LocalDate.of(2026, 1, 1));
    var named = new NamedParameterJdbcTemplate(jdbc);
    return new Fixture(
        jdbc,
        tx,
        student,
        room,
        type.id(),
        new PostedBalanceQueryAdapter(
            new PostedBalanceReadRepositoryAdapter(named, Clock.fixed(NOW, ZoneOffset.UTC))),
        new PublicationWriteRepositoryAdapter(named));
  }

  private static void student(JdbcTemplate jdbc, UUID id) {
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,password_hash,created_at,updated_at) VALUES (?,?,'STUDENT','synthetic',now(),now())",
        id,
        id + "@example.invalid");
    jdbc.update(
        "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at) VALUES (?,?,'Synthetic balance','PENDING',now(),now(),now())",
        id,
        id.toString().replace("-", "").substring(0, 20));
  }

  private UUID invoice(
      Fixture f, UUID student, int month, Instant issuedAt, long issuedRevision, boolean line) {
    return f.tx.execute(s -> {
      UUID result = UUID.randomUUID(), revision = UUID.randomUUID(), invoice = UUID.randomUUID();
      var service = LocalDate.of(2026, month, 1);
      f.jdbc.update(
          "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES (?,?,?,1,'ISSUED',?)",
          result,
          student,
          service,
          revision);
      f.jdbc.update(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,'ISSUED','{}','{}',?,?)",
          revision,
          result,
          Timestamp.from(issuedAt),
          f.student);
      f.jdbc.update(
          "INSERT INTO finance_invoice(id,month_result_id,reference,issued_at,due_date,original_total,basis_revision,issued_ledger_revision) VALUES (?,?,?,?,?,100,?,?)",
          invoice,
          result,
          invoice.toString(),
          Timestamp.from(issuedAt),
          DUE,
          revision,
          issuedRevision);
      if (line)
        f.jdbc.update(
            "INSERT INTO finance_invoice_line(id,invoice_id,room_id,room_type_id,service_month,kind,nights,month_days,quantity,exact_basis,rounded_amount,rounding_rule_version,assignment_revision,rent_revision,basis_refs_json) VALUES (?,?,?,?,?,'RENT',1,?,1,'{}',100,'v1','synthetic-residency-revision','synthetic-rent-revision','{}')",
            UUID.randomUUID(),
            invoice,
            f.room,
            f.roomType,
            service,
            service.lengthOfMonth());
      return invoice;
    });
  }

  private UUID original(Fixture f, UUID student, int month, Instant postedAt, boolean line) {
    return f.tx.execute(s -> {
      long next =
          f.jdbc.queryForObject(
              "SELECT ledger_revision+1 FROM finance_publication_fence WHERE id=1", Long.class);
      UUID invoice = invoice(f, student, month, ISSUE, next, line);
      lock(f, invoice);
      f.publisher.publish(
          List.of(posting(f, invoice, Kind.ORIGINAL, 100, invoice)), List.of(), postedAt);
      return invoice;
    });
  }

  private static void lock(Fixture f, UUID invoice) {
    f.jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR KEY SHARE", f.student);
    f.jdbc.queryForList("SELECT id FROM finance_invoice WHERE id=? FOR UPDATE", invoice);
  }

  private Posting posting(Fixture f, UUID invoice, Kind kind, long amount, UUID source) {
    return new Posting(
        UUID.randomUUID(), invoice, kind, BigInteger.valueOf(amount), source, f.student);
  }

  private void postVerified(Fixture f, UUID invoice, Kind kind, long amount, Instant when) {
    f.tx.executeWithoutResult(status -> {
      lock(f, invoice);
      var leg = posting(f, invoice, kind, amount, UUID.randomUUID());
      f.publisher.publish(List.of(leg), List.of(), when);
      VerifiedReceiptFixtures.retain(f.jdbc, leg.id());
    });
  }

  private Published post(
      Fixture f, UUID invoice, Kind kind, long amount, UUID source, Instant when) {
    return f.tx.execute(s -> {
      lock(f, invoice);
      var published =
          f.publisher.publish(List.of(posting(f, invoice, kind, amount, source)), List.of(), when);
      PaymentActionTestRows.mirrorLedger(f.jdbc, invoice);
      return published;
    });
  }

  private void adjustment(Fixture f, UUID invoice, long amount, Instant when, boolean publish) {
    f.tx.executeWithoutResult(s -> {
      UUID evidence = UUID.randomUUID(),
          correction = UUID.randomUUID(),
          adjustment = UUID.randomUUID();
      new EvidenceWriteRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc))
          .store(
              FinanceEvidence.create(
                  evidence,
                  FinanceEvidence.Kind.CORRECTION,
                  "text/plain",
                  "Synthetic posted correction evidence".getBytes(StandardCharsets.UTF_8),
                  f.student,
                  when));
      f.jdbc.update(
          "INSERT INTO finance_source_correction(id,source_kind,source_id,previous_revision,corrected_revision,evidence_reference,reason,actor_id,recorded_at) VALUES (?,'READING',?,'1','2',?,'Synthetic posted correction',?,?)",
          correction,
          UUID.randomUUID(),
          evidence,
          f.student,
          Timestamp.from(when));
      lock(f, invoice);
      long ledgerRevision;
      Instant postedAt;
      if (publish) {
        var p =
            f.publisher.publish(
                List.of(posting(f, invoice, Kind.ADJUSTMENT, amount, adjustment)), List.of(), when);
        ledgerRevision = p.revision();
        postedAt = p.postedAt();
      } else {
        // Deliberately corrupt source-only fixture proves rejection of a missing ledger posting.
        ledgerRevision =
            f.jdbc.queryForObject(
                "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class);
        postedAt = when;
      }
      f.jdbc.update(
          "INSERT INTO finance_adjustment(id,invoice_id,amount,reason,actor,posted_at,service_period,source_correction_identity,ledger_revision) VALUES (?,?,?,'Synthetic posted correction',?,?,'2026-10-01',?,?)",
          adjustment,
          invoice,
          amount,
          f.student,
          Timestamp.from(postedAt),
          correction,
          ledgerRevision);
    });
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  void listedPageEqualsTheWholeScopeReadForEveryCutOrderMonthAndPage() throws Exception {
    var f = fixture();
    var second = UUID.randomUUID();
    student(f.jdbc, second);
    var invoices = new InvoiceSnapshotReadRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc));
    assertSameList(invoices, f.query.captureReadReference(NOW));

    // Equal issue times make every issue order fall back to the ID.
    var paid = original(f, f.student, 11, ISSUE, true);
    original(f, second, 11, ISSUE, true);
    original(f, f.student, 10, ISSUE, true);
    // Issued at ISSUE but posted, and so in the cut, only from LATE.
    original(f, second, 10, LATE, true);
    post(f, paid, Kind.RECEIPT, -40, UUID.randomUUID(), LATE.plusSeconds(1));
    adjustment(f, paid, 20, LATE.plusSeconds(2), true);
    // Rows the publisher never writes. Their event times disagree with the fence's last_posted_at,
    // so a list that took the cut from the fence instead of the ledger would get them wrong.
    originalPostedAt(f, f.student, 9, ISSUE, LATE.plusSeconds(60));
    originalPostedAt(f, second, 9, LATE.plusSeconds(60), ISSUE);
    invoice(f, f.student, 8, ISSUE, 1, true);

    long head = f.query.captureReadReference(NOW).ledgerRevision();
    for (var asOf :
        List.of(ISSUE.minusSeconds(1), ISSUE, LATE, LATE.plusSeconds(30), LATE.plusSeconds(60)))
      for (long revision = 0; revision <= head; revision++)
        assertSameList(invoices, new BalanceReference(asOf, revision));

    var cut = f.query.captureReadReference(NOW);
    var newest = InvoiceSnapshotReadRepository.Sort.ISSUED_DESC;
    var before = invoices.list(cut, null, 0, 20, newest);
    assertThat(before.total()).isEqualTo(7);
    try (var executor = Executors.newSingleThreadExecutor()) {
      var publishing =
          executor.submit(() -> {
            for (int i = 0; i < 25; i++)
              post(f, paid, Kind.RECEIPT, -1, UUID.randomUUID(), NOW.minusSeconds(60 - i));
            original(f, second, 8, NOW.minusSeconds(1), true);
          });
      while (!publishing.isDone())
        assertThat(invoices.list(cut, null, 0, 20, newest)).isEqualTo(before);
      publishing.get(30, TimeUnit.SECONDS);
    }
    assertThat(invoices.list(cut, null, 0, 20, newest)).isEqualTo(before);
    var after = f.query.captureReadReference(NOW);
    assertThat(invoices.list(after, null, 0, 20, newest).total()).isEqualTo(8);
    assertSameList(invoices, after);
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  @Tag("AC-S2-F15-008-04")
  void listedPageFlagsItsOwnDamageAndStillChecksTheWholeScopeAgainstTheHead() throws Exception {
    var f = fixture();
    var invoices = new InvoiceSnapshotReadRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc));
    var sound = original(f, f.student, 11, ISSUE, true);
    original(f, f.student, 10, LATE, false);
    invoice(f, f.student, 9, ISSUE.minusSeconds(1), 1, true);
    var orphanReceipt = original(f, f.student, 8, ISSUE, true);
    f.tx.executeWithoutResult(status -> {
      lock(f, orphanReceipt);
      f.publisher.publish(
          List.of(posting(f, orphanReceipt, Kind.RECEIPT, -1, UUID.randomUUID())), List.of(), LATE);
    });
    var cut = f.query.captureReadReference(NOW);
    var oldest = InvoiceSnapshotReadRepository.Sort.ISSUED_ASC;
    var july = LocalDate.of(2026, 7, 1);
    var november = LocalDate.of(2026, 11, 1);
    assertSameList(invoices, cut);
    var items = invoices.list(cut, null, 0, 20, oldest).items();
    assertThat(items).hasSize(4);
    assertThat(items)
        .filteredOn(i -> i.balance().complete())
        .extracting(i -> i.balance().invoiceId())
        .containsExactly(sound);
    assertThat(items)
        .filteredOn(i -> !i.balance().complete())
        .allSatisfy(i -> {
          assertThat(i.balance().positiveOutstanding()).isNull();
          assertThat(i.balance().completenessReasons()).isNotEmpty();
        });
    // The student collection fails on damage outside its page, so it keeps the whole-scope read.
    assertThat(invoices.read(cut, null, f.student, null, 9, 1, oldest).scopeComplete()).isFalse();

    // An invoice beyond the committed head fails every page of a scope that holds it.
    invoice(f, f.student, 7, ISSUE, 1000, true);
    for (int page : List.of(0, 9)) {
      assertThatIllegalStateException().isThrownBy(() -> invoices.list(cut, null, page, 1, oldest));
      assertThatIllegalStateException().isThrownBy(() -> invoices.list(cut, july, page, 1, oldest));
    }
    assertThat(invoices.list(cut, november, 0, 20, oldest).total()).isOne();
    var beyondHead = new BalanceReference(NOW, cut.ledgerRevision() + 1);
    assertThatIllegalStateException()
        .isThrownBy(() -> invoices.list(beyondHead, november, 0, 20, oldest));
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  @Tag("AC-S2-F15-008-05")
  void reportRowsAfterAKeyEqualTheReportPageForEveryStatusCutAndPageBoundary() throws Exception {
    var f = fixture();
    var second = UUID.randomUUID();
    student(f.jdbc, second);
    original(f, f.student, 12, ISSUE, true);
    var partial = original(f, second, 12, ISSUE, true);
    post(f, partial, Kind.RECEIPT, -40, UUID.randomUUID(), LATE);
    var paid = original(f, f.student, 11, ISSUE, true);
    var paidReceipt = UUID.randomUUID();
    post(f, paid, Kind.RECEIPT, -100, paidReceipt, LATE);
    post(f, paid, Kind.REVERSAL, 100, UUID.randomUUID(), LATE.plusSeconds(20));
    var credit = original(f, second, 11, ISSUE, true);
    post(f, credit, Kind.RECEIPT, -150, UUID.randomUUID(), LATE);
    var adjusted = original(f, f.student, 10, ISSUE, true);
    adjustment(f, adjusted, 25, LATE.plusSeconds(1), true);
    var settled = original(f, second, 10, ISSUE, true);
    post(f, settled, Kind.RECEIPT, -100, UUID.randomUUID(), LATE);
    var secondCredit = original(f, f.student, 8, ISSUE, true);
    post(f, secondCredit, Kind.RECEIPT, -130, UUID.randomUUID(), LATE);
    var secondSettled = original(f, second, 8, ISSUE, true);
    post(f, secondSettled, Kind.RECEIPT, -100, UUID.randomUUID(), LATE);
    // Its receipt is in earlier cuts than its original, so those cuts must not list it at all.
    originalPostedAt(f, f.student, 9, ISSUE, LATE.plusSeconds(60));
    var early =
        f.jdbc.queryForObject(
            "SELECT i.id FROM finance_invoice i JOIN finance_month_result m ON m.id=i.month_result_id WHERE m.billing_month='2026-09-01'",
            UUID.class);
    post(f, early, Kind.RECEIPT, -30, UUID.randomUUID(), LATE);
    original(f, second, 9, ISSUE, true);

    long head = f.query.captureReadReference(NOW).ledgerRevision();
    var compared = EnumSet.noneOf(BalanceFilter.Status.class);
    for (var asOf : List.of(ISSUE, LATE, LATE.plusSeconds(1), LATE.plusSeconds(30), NOW))
      for (long revision : List.of(head / 2, head - 2, head))
        compared.addAll(assertSameReportRows(f, new BalanceReference(asOf, revision)));
    assertThat(compared).containsExactlyInAnyOrder(BalanceFilter.Status.values());

    // What is published between two pages stays out of the report that started before it.
    var cut = f.query.captureReadReference(NOW);
    var filter = BalanceFilter.outstanding();
    var first = f.query.readReportAt(cut, filter, Optional.empty(), 2);
    var key = first.nextKey().orElseThrow();
    var before = f.query.reportRowsAfter(cut, filter, key, 100);
    assertThat(before.rows()).isNotEmpty();
    var last = before.rows().getLast();
    post(
        f,
        last.invoiceId(),
        Kind.RECEIPT,
        last.positiveOutstanding().negate().longValueExact(),
        UUID.randomUUID(),
        NOW.minusSeconds(1));
    var third = UUID.randomUUID();
    student(f.jdbc, third);
    original(f, third, 12, NOW.minusSeconds(1), true);
    assertThat(f.query.reportRowsAfter(cut, filter, key, 100)).isEqualTo(before);
    assertThat(f.query.reportRowsAfter(f.query.captureReadReference(NOW), filter, key, 100).rows())
        .extracting(BalanceRow::invoiceId)
        .doesNotContain(last.invoiceId());

    assertThatIllegalArgumentException()
        .isThrownBy(
            () -> f.query.reportRowsAfter(new BalanceReference(NOW, 999), filter, key, 100));

    // Damage that arrives after the first page still marks the row it hits.
    var next = before.rows().getFirst();
    adjustment(f, next.invoiceId(), 5, NOW.minusSeconds(2), false);
    var damagedCut = f.query.captureReadReference(NOW);
    assertThat(f.query.reportRowsAfter(damagedCut, filter, key, 100).rows())
        .filteredOn(r -> r.invoiceId().equals(next.invoiceId()))
        .singleElement()
        .satisfies(r -> {
          assertThat(r.complete()).isFalse();
          assertThat(r.completenessReasons()).containsExactly(Coverage.SourceProblem.INCONSISTENT);
        });
  }

  /**
   * Compares the rows after every key of a complete report with the report page after it. Returns
   * the statuses that had a second page to compare.
   */
  private static Set<BalanceFilter.Status> assertSameReportRows(Fixture f, BalanceReference cut) {
    var compared = EnumSet.noneOf(BalanceFilter.Status.class);
    var months = Optional.of(LocalDate.of(2026, 10, 1));
    for (var status : BalanceFilter.Status.values())
      for (var filter :
          List.of(
              new BalanceFilter(Optional.empty(), Optional.empty(), Optional.empty(), status),
              new BalanceFilter(
                  Optional.of(Set.of(f.student)), months, Optional.empty(), status))) {
        var page = f.query.readReportAt(cut, filter, Optional.empty(), 1);
        assertThat(page.complete()).isTrue();
        while (page.nextKey().isPresent()) {
          var key = page.nextKey().get();
          page = f.query.readReportAt(cut, filter, Optional.of(key), 1);
          assertThat(f.query.reportRowsAfter(cut, filter, key, 1))
              .as("%s %s after %s", cut, filter, key)
              .isEqualTo(new BalanceSlice(page.rows(), page.reference(), page.nextKey()));
          compared.add(status);
        }
      }
    return compared;
  }

  /** Compares every page of the list, and one past the end, with the whole-scope read. */
  private static void assertSameList(InvoiceSnapshotReadRepository invoices, BalanceReference cut) {
    for (var sort : InvoiceSnapshotReadRepository.Sort.values())
      for (var month : new LocalDate[] {null, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 11, 1)})
        for (int page = 0; ; page++) {
          var expected = invoices.read(cut, null, null, month, page, 3, sort);
          var actual = invoices.list(cut, month, page, 3, sort);
          assertThat(actual)
              .as("%s %s %s page %s", cut, sort, month, page)
              .isEqualTo(
                  new InvoiceSnapshotReadRepository.Listing(
                      expected.items(), expected.total(), page, 3));
          if (expected.items().isEmpty()) break;
        }
  }

  /** An original whose event time does not follow the publication order. */
  private void originalPostedAt(
      Fixture f, UUID student, int month, Instant issuedAt, Instant postedAt) {
    f.tx.executeWithoutResult(s -> {
      long next =
          f.jdbc.queryForObject(
              "SELECT ledger_revision+1 FROM finance_publication_fence WHERE id=1", Long.class);
      UUID invoice = invoice(f, student, month, issuedAt, next, true);
      f.jdbc.update(
          "INSERT INTO finance_ledger_event(id,invoice_id,kind,signed_amount,source_id,actor_id,ledger_revision,event_ordinal,posted_at) VALUES (?,?,'ORIGINAL',100,?,?,?,0,?)",
          UUID.randomUUID(),
          invoice,
          invoice,
          f.student,
          next,
          Timestamp.from(postedAt));
      f.jdbc.update("UPDATE finance_publication_fence SET ledger_revision=? WHERE id=1", next);
    });
  }

  private BalancePage read(
      Fixture f,
      BalanceReference ref,
      BalanceFilter filter,
      Optional<InvoiceKey> after,
      int limit) {
    return f.query.readAt(ref, filter, after, limit);
  }
}
