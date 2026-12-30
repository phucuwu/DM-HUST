package vn.edu.hust.dmhust.modules.finance.acceptance;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.IntConsumer;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.domain.ChargeAdjustment;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Kind;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Posting;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Published;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.AdjustmentWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.EvidenceWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PublicationWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.support.PaymentActionTestRows;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;

/**
 * T141 benchmark dataset: 3,000 students, five billing months, one issued invoice per student-month
 * (15,000 invoices, three charge lines each), posted adjustments with their retained correction
 * origin, and synthetic posted receipts (full, partial, overpaid, reversed, late). The
 * invoice/result/line rows are SQL fixtures that satisfy every Finance constraint; every ledger
 * effect goes through C's real {@link PublicationWriteRepositoryAdapter} and every adjustment
 * through C's real {@link AdjustmentWriteRepositoryAdapter}. Receipts are already-posted ledger
 * facts that exercise C's projection only; they are not an F16 receipt adapter.
 *
 * <p>The generator is deterministic (fixed seed) and keeps an independent in-memory oracle of every
 * posted effect, so a read at any reference can be checked row by row.
 */
final class PostedBalanceBenchmarkDataset {
  static final int STUDENTS = 3_000;
  static final List<YearMonth> MONTHS =
      List.of(
          YearMonth.of(2026, 7),
          YearMonth.of(2026, 8),
          YearMonth.of(2026, 9),
          YearMonth.of(2026, 10),
          YearMonth.of(2026, 11));
  static final int ISSUE_BATCH = 250;
  static final int POSTING_BATCH = 500;
  static final int BEDS_PER_ROOM = 8;
  static final long SEED = 20_261_229L;

  /** One posted ledger effect, as the oracle keeps it. */
  record Event(UUID invoice, Kind kind, BigInteger amount, long revision, Instant postedAt) {}

  /** The immutable issued-invoice metadata. */
  record InvoiceFact(
      UUID id,
      String reference,
      UUID student,
      LocalDate billingMonth,
      LocalDate dueDate,
      BigInteger originalTotal) {}

  /** The balance an invoice must have at a reference, computed only from the oracle. */
  record Expected(
      InvoiceFact invoice,
      BigInteger netAdjustments,
      BigInteger charges,
      BigInteger netReceipts,
      BigInteger outstanding,
      BigInteger credit) {}

  private enum Plan {
    FULL,
    PARTIAL,
    OVERPAID,
    REVERSED,
    LATE,
    UNPAID
  }

  private final JdbcTemplate jdbc;
  private final TransactionTemplate tx;
  private final PublicationWriteRepositoryAdapter publisher;
  private final AdjustmentWriteRepositoryAdapter adjustments;
  private final EvidenceWriteRepositoryAdapter evidence;
  private final Random random = new Random(SEED);

  final List<UUID> students = new ArrayList<>();
  final Map<UUID, InvoiceFact> invoices = new LinkedHashMap<>();
  final List<Event> events = new ArrayList<>();
  final Map<Kind, Integer> postingCounts = new EnumMap<>(Kind.class);
  final Map<String, Integer> planCounts = new LinkedHashMap<>();
  int publications;
  int adjustmentRows;
  int lineRows;
  UUID actor;
  private final List<UUID> rooms = new ArrayList<>();
  private UUID roomType;
  private final Map<UUID, BigInteger> chargesByInvoice = new LinkedHashMap<>();
  private List<UUID> lateFromPreviousMonth = List.of();

  PostedBalanceBenchmarkDataset(JdbcTemplate jdbc, TransactionTemplate tx) {
    this.jdbc = jdbc;
    this.tx = tx;
    var named = new NamedParameterJdbcTemplate(jdbc);
    this.publisher = new PublicationWriteRepositoryAdapter(named);
    this.adjustments = new AdjustmentWriteRepositoryAdapter(named);
    this.evidence = new EvidenceWriteRepositoryAdapter(named);
  }

  /** The service month's issue instant: 08:00 Vietnam time on the first day of the next month. */
  static Instant issuedAt(YearMonth month) {
    return month.plusMonths(1).atDay(1).atTime(1, 0).toInstant(ZoneOffset.UTC);
  }

  /** Builds the dataset; {@code afterMonth} runs once each month's postings are committed. */
  void build(IntConsumer afterMonth) {
    people();
    for (int m = 0; m < MONTHS.size(); m++) {
      YearMonth month = MONTHS.get(m);
      Instant issue = issuedAt(month);
      List<UUID> issued = issue(month, issue);
      adjust(month, issued, issue.plus(Duration.ofDays(3)));
      receipts(issued, issue.plus(Duration.ofDays(10)), issue.plus(Duration.ofDays(12)));
      afterMonth.accept(m);
    }
  }

  private void people() {
    actor = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic Finance benchmark','no-login',now(),now())",
        actor,
        actor + "@example.invalid");
    List<Object[]> accounts = new ArrayList<>(), profiles = new ArrayList<>();
    for (int i = 0; i < STUDENTS; i++) {
      UUID id = new UUID(0x15_000L, i + 1L);
      students.add(id);
      accounts.add(new Object[] {id, "bench-" + i + "@example.invalid"});
      profiles.add(new Object[] {id, String.format("BENCH%08d", i)});
    }
    jdbc.batchUpdate(
        "INSERT INTO user_account(id,login_email,classification,password_hash,created_at,updated_at) VALUES (?,?,'STUDENT','synthetic',now(),now())",
        accounts);
    jdbc.batchUpdate(
        "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at) VALUES (?,?,'Synthetic benchmark','PENDING',now(),now(),now())",
        profiles);
    var housing = new HousingFixtures(jdbc);
    var type =
        housing.roomType(
            "Synthetic benchmark type", BEDS_PER_ROOM, 450_000, "ACTIVE", LocalDate.of(2026, 1, 1));
    roomType = type.id();
    UUID building = housing.building(5);
    for (int r = 0; r < STUDENTS / BEDS_PER_ROOM; r++)
      rooms.add(
          housing.room(
              building,
              Integer.toString(1 + r % 5),
              String.format("R%04d", r),
              type,
              "AVAILABLE",
              LocalDate.of(2026, 1, 1)));
  }

  private List<UUID> issue(YearMonth month, Instant issuedAt) {
    LocalDate service = month.atDay(1);
    LocalDate due = month.plusMonths(1).atDay(15);
    int days = month.lengthOfMonth();
    List<UUID> issued = new ArrayList<>();
    for (int from = 0; from < STUDENTS; from += ISSUE_BATCH) {
      int start = from, end = Math.min(STUDENTS, from + ISSUE_BATCH);
      tx.executeWithoutResult(s -> {
        long next =
            jdbc.queryForObject(
                "SELECT ledger_revision+1 FROM finance_publication_fence WHERE id=1 FOR UPDATE",
                Long.class);
        List<Object[]> results = new ArrayList<>(), revisions = new ArrayList<>();
        List<Object[]> invoiceRows = new ArrayList<>(), rents = new ArrayList<>();
        List<Object[]> utilities = new ArrayList<>();
        List<Posting> postings = new ArrayList<>();
        List<InvoiceFact> facts = new ArrayList<>();
        for (int i = start; i < end; i++) {
          UUID student = students.get(i), room = rooms.get(i / BEDS_PER_ROOM);
          UUID result = UUID.randomUUID(), revision = UUID.randomUUID();
          UUID invoice = UUID.randomUUID();
          long rent = 450_000;
          long electricity = 40_000 + random.nextInt(260_001);
          long water = 15_000 + random.nextInt(105_001);
          BigInteger total = BigInteger.valueOf(rent + electricity + water);
          String reference = String.format("INV-%s-%04d", month, i);
          results.add(new Object[] {result, student, service, revision});
          revisions.add(new Object[] {revision, result, Timestamp.from(issuedAt), actor});
          invoiceRows.add(
              new Object[] {
                invoice, result, reference, Timestamp.from(issuedAt), due, total, revision, next
              });
          rents.add(new Object[] {UUID.randomUUID(), invoice, room, roomType, service, days, rent});
          utilities.add(
              new Object[] {
                UUID.randomUUID(),
                invoice,
                room,
                roomType,
                service,
                "ELECTRICITY",
                days,
                electricity / 3_000,
                electricity
              });
          utilities.add(
              new Object[] {
                UUID.randomUUID(),
                invoice,
                room,
                roomType,
                service,
                "WATER",
                days,
                water / 10_000,
                water
              });
          postings.add(
              new Posting(UUID.randomUUID(), invoice, Kind.ORIGINAL, total, invoice, actor));
          facts.add(new InvoiceFact(invoice, reference, student, service, due, total));
        }
        jdbc.batchUpdate(
            "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES (?,?,?,1,'ISSUED',?)",
            results);
        jdbc.batchUpdate(
            "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,'ISSUED','{}','{}',?,?)",
            revisions);
        jdbc.batchUpdate(
            "INSERT INTO finance_invoice(id,month_result_id,reference,issued_at,due_date,original_total,basis_revision,issued_ledger_revision) VALUES (?,?,?,?,?,?,?,?)",
            invoiceRows);
        jdbc.batchUpdate(
            "INSERT INTO finance_invoice_line(id,invoice_id,room_id,room_type_id,service_month,kind,nights,month_days,quantity,exact_basis,rounded_amount,rounding_rule_version,assignment_revision,rent_revision,basis_refs_json) VALUES (?,?,?,?,?,'RENT',?,?,1,'{}',?,'v1','synthetic-residency-revision','synthetic-rent-revision','{}')",
            rents.stream()
                .map(r -> new Object[] {r[0], r[1], r[2], r[3], r[4], r[5], r[5], r[6]})
                .toList());
        jdbc.batchUpdate(
            "INSERT INTO finance_invoice_line(id,invoice_id,room_id,room_type_id,service_month,kind,nights,month_days,quantity,exact_basis,rounded_amount,rounding_rule_version,assignment_revision,reading_revision,tariff_revision,basis_refs_json) VALUES (?,?,?,?,?,?,?,?,?,'{}',?,'v1','synthetic-residency-revision','synthetic-reading-revision','synthetic-tariff-revision','{}')",
            utilities.stream()
                .map(u -> new Object[] {u[0], u[1], u[2], u[3], u[4], u[5], u[6], u[6], u[7], u[8]})
                .toList());
        Published p = publisher.publish(postings, List.of(), issuedAt);
        if (p.revision() != next)
          throw new IllegalStateException("Fixture expected revision " + next);
        publications++;
        lineRows += rents.size() + utilities.size();
        for (var fact : facts) {
          invoices.put(fact.id(), fact);
          chargesByInvoice.put(fact.id(), fact.originalTotal());
          events.add(
              new Event(
                  fact.id(), Kind.ORIGINAL, fact.originalTotal(), p.revision(), p.postedAt()));
          issued.add(fact.id());
        }
        count(Kind.ORIGINAL, facts.size());
      });
    }
    return issued;
  }

  /** One retained correction origin per month links about 10% of that month's invoices. */
  private void adjust(YearMonth month, List<UUID> issued, Instant at) {
    var chosen = new ArrayList<>(issued);
    Collections.shuffle(chosen, random);
    var selected = chosen.subList(0, issued.size() / 10);
    tx.executeWithoutResult(s -> {
      UUID proof = UUID.randomUUID(), correction = UUID.randomUUID();
      evidence.store(
          FinanceEvidence.create(
              proof,
              FinanceEvidence.Kind.CORRECTION,
              "text/plain",
              ("Synthetic benchmark correction for " + month).getBytes(StandardCharsets.UTF_8),
              actor,
              at.minus(Duration.ofHours(2))));
      jdbc.update(
          "INSERT INTO finance_source_correction(id,source_kind,source_id,previous_revision,corrected_revision,evidence_reference,reason,actor_id,recorded_at) VALUES (?,'READING',?,'1','2',?,'Synthetic benchmark reading correction',?,?)",
          correction,
          UUID.randomUUID(),
          proof,
          actor,
          Timestamp.from(at.minus(Duration.ofHours(1))));
      List<Posting> postings = new ArrayList<>();
      for (UUID invoice : selected) {
        long magnitude = 5_000 + random.nextInt(45_001);
        BigInteger amount = BigInteger.valueOf(random.nextBoolean() ? magnitude : -magnitude);
        postings.add(
            new Posting(
                UUID.randomUUID(), invoice, Kind.ADJUSTMENT, amount, UUID.randomUUID(), actor));
      }
      // The adjustment row's id is the ledger source id, as C's adjustment command records it.
      postings =
          postings.stream()
              .map(p ->
                  new Posting(p.id(), p.invoiceId(), p.kind(), p.signedAmount(), p.id(), actor))
              .toList();
      Published p = publisher.publish(postings, List.of(), at);
      publications++;
      for (var posting : postings) {
        BigInteger before = chargesByInvoice.get(posting.invoiceId());
        adjustments.insert(
            new ChargeAdjustment(
                posting.sourceId(),
                posting.invoiceId(),
                posting.signedAmount(),
                "Synthetic benchmark reading correction",
                actor,
                p.postedAt(),
                month.atDay(1),
                correction,
                p.revision()),
            before);
        chargesByInvoice.put(posting.invoiceId(), before.add(posting.signedAmount()));
        events.add(
            new Event(
                posting.invoiceId(),
                Kind.ADJUSTMENT,
                posting.signedAmount(),
                p.revision(),
                p.postedAt()));
        adjustmentRows++;
      }
      count(Kind.ADJUSTMENT, postings.size());
    });
  }

  /**
   * This month's receipts plus last month's late payers at {@code receiptAt}; reversals of some of
   * this month's receipts at {@code reversalAt}. Late payments post against an older service month
   * after the historical reference, which must not move that reference.
   */
  private void receipts(List<UUID> issued, Instant receiptAt, Instant reversalAt) {
    List<Posting> receipts = new ArrayList<>(), reversals = new ArrayList<>();
    for (UUID invoice : lateFromPreviousMonth)
      receipts.add(receipt(invoice, chargesByInvoice.get(invoice)));
    List<UUID> late = new ArrayList<>();
    for (UUID invoice : issued) {
      BigInteger charges = chargesByInvoice.get(invoice);
      Plan plan = plan();
      planCounts.merge(plan.name(), 1, Integer::sum);
      switch (plan) {
        case FULL -> receipts.add(receipt(invoice, charges));
        case PARTIAL ->
            receipts.add(
                receipt(
                    invoice,
                    charges
                        .multiply(BigInteger.valueOf(30 + random.nextInt(51)))
                        .divide(BigInteger.valueOf(100))));
        case OVERPAID ->
            receipts.add(
                receipt(invoice, charges.add(BigInteger.valueOf(10_000 + random.nextInt(90_001)))));
        case REVERSED -> {
          Posting receipt = receipt(invoice, charges);
          receipts.add(receipt);
          reversals.add(
              new Posting(
                  UUID.randomUUID(),
                  invoice,
                  Kind.REVERSAL,
                  receipt.signedAmount().negate(),
                  UUID.randomUUID(),
                  actor));
        }
        case LATE -> late.add(invoice);
        case UNPAID -> {}
      }
    }
    lateFromPreviousMonth = late;
    publish(receipts, receiptAt);
    publish(reversals, reversalAt);
  }

  private Plan plan() {
    int draw = random.nextInt(100);
    if (draw < 45) return Plan.FULL;
    if (draw < 60) return Plan.PARTIAL;
    if (draw < 65) return Plan.OVERPAID;
    if (draw < 68) return Plan.REVERSED;
    if (draw < 75) return Plan.LATE;
    return Plan.UNPAID;
  }

  private Posting receipt(UUID invoice, BigInteger amount) {
    return new Posting(
        UUID.randomUUID(), invoice, Kind.RECEIPT, amount.negate(), UUID.randomUUID(), actor);
  }

  private void publish(List<Posting> postings, Instant at) {
    for (int from = 0; from < postings.size(); from += POSTING_BATCH) {
      var chunk = postings.subList(from, Math.min(postings.size(), from + POSTING_BATCH));
      tx.executeWithoutResult(s -> {
        Published p = publisher.publish(chunk, List.of(), at);
        publications++;
        for (var posting : chunk)
          events.add(
              new Event(
                  posting.invoiceId(),
                  posting.kind(),
                  posting.signedAmount(),
                  p.revision(),
                  p.postedAt()));
        count(chunk.getFirst().kind(), chunk.size());
        // P-6: each synthetic receipt or reversal gets the F16 action it reconciles with.
        chunk.stream()
            .map(Posting::invoiceId)
            .distinct()
            .forEach(invoice -> PaymentActionTestRows.mirrorLedger(jdbc, invoice));
      });
    }
  }

  private void count(Kind kind, int n) {
    postingCounts.merge(kind, n, Integer::sum);
  }

  /** The oracle: every invoice and amount visible at {@code ref}, from posted effects only. */
  Map<UUID, Expected> expectedAt(BalanceReference ref) {
    Map<UUID, BigInteger[]> sums = new LinkedHashMap<>();
    for (Event e : events) {
      if (e.revision() > ref.ledgerRevision() || e.postedAt().isAfter(ref.asOf())) continue;
      BigInteger[] s =
          sums.computeIfAbsent(
              e.invoice(), k -> new BigInteger[] {null, BigInteger.ZERO, BigInteger.ZERO});
      switch (e.kind()) {
        case ORIGINAL -> s[0] = e.amount();
        case ADJUSTMENT -> s[1] = s[1].add(e.amount());
        case RECEIPT, REVERSAL -> s[2] = s[2].subtract(e.amount());
        default -> throw new IllegalStateException("Unexpected kind " + e.kind());
      }
    }
    Map<UUID, Expected> result = new LinkedHashMap<>();
    sums.forEach((id, s) -> {
      if (s[0] == null) return;
      BigInteger charges = s[0].add(s[1]);
      result.put(
          id,
          new Expected(
              invoices.get(id),
              s[1],
              charges,
              s[2],
              charges.subtract(s[2]).max(BigInteger.ZERO),
              s[2].subtract(charges).max(BigInteger.ZERO)));
    });
    return result;
  }
}
