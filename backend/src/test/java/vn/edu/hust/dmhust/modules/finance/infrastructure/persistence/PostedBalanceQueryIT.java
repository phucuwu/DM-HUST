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
import vn.edu.hust.dmhust.modules.finance.contract.*;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.*;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.support.SharedPostgres;

/** Synthetic posted ledger facts test C's producer; these are not an F16 receipt adapter. */
class PostedBalanceQueryIT {
  private static final Instant ISSUE = Instant.parse("2026-12-01T00:00:00Z");
  private static final Instant LATE = ISSUE.plusSeconds(86400);
  private static final Instant NOW = Instant.parse("2026-12-09T00:00:00Z");
  private static final LocalDate DUE = LocalDate.of(2026, 12, 3);

  @Test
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

  private Published post(
      Fixture f, UUID invoice, Kind kind, long amount, UUID source, Instant when) {
    return f.tx.execute(s -> {
      lock(f, invoice);
      return f.publisher.publish(
          List.of(posting(f, invoice, kind, amount, source)), List.of(), when);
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

  private BalancePage read(
      Fixture f,
      BalanceReference ref,
      BalanceFilter filter,
      Optional<InvoiceKey> after,
      int limit) {
    return f.query.readAt(ref, filter, after, limit);
  }
}
