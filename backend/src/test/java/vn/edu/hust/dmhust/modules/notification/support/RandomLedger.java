package vn.edu.hust.dmhust.modules.notification.support;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Small random finance ledgers for tests of the debt report: part, full and over payments,
 * reversals, moves, adjustments, students with several invoices in one month, months without
 * invoices, and most kinds of damage that 2.06 reports as MISSING or INCONSISTENT.
 *
 * <p>Rows are written directly, with triggers and foreign keys off, because no production writer
 * can produce a damaged ledger. Use it only on a database of its own.
 */
public final class RandomLedger {
  private static final Instant START = Instant.parse("2025-01-01T00:00:00Z");

  /** One statement each; {@code ?} is the damaged invoice. */
  private static final List<String> DAMAGE =
      List.of(
          "DELETE FROM finance_invoice_line WHERE invoice_id=?",
          "DELETE FROM finance_invoice_line WHERE id=(SELECT id FROM finance_invoice_line WHERE invoice_id=? ORDER BY id LIMIT 1)",
          "UPDATE finance_invoice_line SET rounded_amount=rounded_amount+1 WHERE invoice_id=?",
          "DELETE FROM finance_ledger_event WHERE invoice_id=? AND kind='ORIGINAL'",
          "UPDATE finance_ledger_event SET signed_amount=signed_amount+1 WHERE invoice_id=? AND kind='ORIGINAL'",
          "UPDATE finance_ledger_event SET posted_at=posted_at+interval '200 days' WHERE invoice_id=? AND kind='ORIGINAL'",
          "UPDATE finance_ledger_event SET source_id=gen_random_uuid() WHERE invoice_id=? AND kind='ORIGINAL'",
          "INSERT INTO finance_ledger_event SELECT gen_random_uuid(),kind,signed_amount,posted_at,ledger_revision,(SELECT MAX(event_ordinal)+1 FROM finance_ledger_event),gen_random_uuid(),actor_id,invoice_id FROM finance_ledger_event WHERE invoice_id=? AND kind='ORIGINAL' AND source_id=invoice_id",
          "DELETE FROM finance_ledger_event WHERE invoice_id=? AND kind='RECEIPT'",
          "UPDATE finance_ledger_event SET signed_amount=signed_amount-1 WHERE invoice_id=? AND kind='RECEIPT'",
          "UPDATE finance_ledger_event SET posted_at=posted_at+interval '1 second' WHERE invoice_id=? AND kind<>'ORIGINAL'",
          "UPDATE finance_ledger_event SET actor_id=gen_random_uuid() WHERE invoice_id=? AND kind<>'ORIGINAL'",
          "DELETE FROM finance_ledger_event WHERE invoice_id=? AND kind IN('ADJUSTMENT','REVERSAL')",
          "DELETE FROM finance_payment_posting_action WHERE invoice_id=?",
          "UPDATE finance_payment_posting_action SET amount_vnd=amount_vnd+5 WHERE invoice_id=?",
          "UPDATE finance_payment_posting_action SET ledger_revision=ledger_revision+1 WHERE source_invoice_id=?",
          "DELETE FROM finance_adjustment WHERE invoice_id=?",
          "UPDATE finance_adjustment SET amount=amount+7 WHERE invoice_id=?",
          "INSERT INTO finance_adjustment SELECT gen_random_uuid(),id,-9,'Unposted',gen_random_uuid(),issued_at,'2025-01-01',gen_random_uuid(),issued_ledger_revision FROM finance_invoice WHERE id=?",
          "UPDATE finance_publication_fence SET ledger_revision=(SELECT issued_ledger_revision FROM finance_invoice WHERE id=?)");

  private record Invoice(UUID id, UUID student, long total, Instant issuedAt) {}

  private final Connection connection;
  private final Random random;
  private final List<UUID> students = new ArrayList<>();
  private final List<LocalDate> months = new ArrayList<>();
  private final List<Invoice> invoices = new ArrayList<>();
  private Instant time = START;
  private long revision;

  private RandomLedger(Connection connection, long seed) {
    this.connection = connection;
    this.random = new Random(seed);
  }

  /** Lets a student have several invoices in one month, so that only the invoice id differs. */
  public static void allowSeveralInvoicesPerMonth(Connection connection) throws SQLException {
    try (Statement s = connection.createStatement()) {
      s.execute(
          "ALTER TABLE finance_month_result DROP CONSTRAINT IF EXISTS uq_finance_month_result_student_month");
    }
  }

  /** Replaces the ledger of the database with the one of {@code seed}. */
  public static RandomLedger load(Connection connection, long seed) throws SQLException {
    var ledger = new RandomLedger(connection, seed);
    ledger.write(() -> {
      ledger.clear();
      ledger.fill();
    });
    return ledger;
  }

  public Random random() {
    return random;
  }

  public List<UUID> students() {
    return List.copyOf(students);
  }

  public List<LocalDate> months() {
    return List.copyOf(months);
  }

  /** A time at which the ledger was only partly posted, or its end. */
  public Instant reference() {
    long seconds = Math.max(1, ChronoUnit.SECONDS.between(START, time));
    return random.nextInt(3) == 0 ? time : START.plusSeconds(random.nextLong(seconds));
  }

  /** Posts a receipt and an invoice after the ledger was read, but with an old posting time. */
  public void publishMore() throws SQLException {
    write(() -> {
      time = START.plusSeconds(1);
      pay(invoices.get(random.nextInt(invoices.size())), 10);
      issue(students.get(0), months.get(months.size() - 1));
      head();
    });
  }

  private interface Writes {
    void run() throws SQLException;
  }

  private void write(Writes writes) throws SQLException {
    connection.setAutoCommit(false);
    try (Statement s = connection.createStatement()) {
      s.execute("SET LOCAL session_replication_role=replica");
      writes.run();
      connection.commit();
    } finally {
      connection.rollback();
      connection.setAutoCommit(true);
    }
  }

  private void clear() throws SQLException {
    for (String table :
        List.of(
            "finance_payment_posting_action",
            "finance_adjustment",
            "finance_ledger_event",
            "finance_invoice_line",
            "finance_invoice",
            "finance_month_result")) {
      update("DELETE FROM " + table);
    }
  }

  private void fill() throws SQLException {
    for (int i = 1 + random.nextInt(5); i > 0; i--) {
      students.add(uuid());
    }
    LocalDate month = LocalDate.of(2025, 1, 1);
    for (int i = 1 + random.nextInt(9); i > 0; i--) {
      months.add(month);
      int gap = random.nextInt(12);
      month = month.plusMonths(gap == 0 ? 15 : gap < 3 ? 1 + gap : 1);
    }
    for (int i = random.nextInt(36); i >= 0; i--) {
      issue(pick(students), pick(months));
    }
    for (int i = random.nextInt(2 * invoices.size() + 1); i > 0; i--) {
      Invoice invoice = pick(invoices);
      switch (random.nextInt(6)) {
        case 0 -> adjust(invoice);
        case 1, 2 -> pay(invoice, invoice.total());
        case 3 -> pay(invoice, invoice.total() + 1 + random.nextInt(50));
        default -> pay(invoice, 1 + random.nextLong(invoice.total()));
      }
    }
    head();
    if (random.nextInt(2) == 0) {
      for (int i = 1 + random.nextInt(4); i > 0; i--) {
        update(pick(DAMAGE), pick(invoices).id());
      }
    }
  }

  private void issue(UUID student, LocalDate month) throws SQLException {
    var invoice = new Invoice(uuid(), student, 10 + random.nextInt(500), next());
    UUID result = uuid();
    update(
        "INSERT INTO finance_month_result VALUES (?,?,?,1,'ISSUED',?)",
        result,
        student,
        month,
        uuid());
    update(
        "INSERT INTO finance_invoice(id,month_result_id,reference,issued_at,due_date,original_total,basis_revision,issued_ledger_revision) VALUES (?,?,?,?,?,?,?,?)",
        invoice.id(),
        result,
        "INV-" + invoice.id(),
        Timestamp.from(invoice.issuedAt()),
        LocalDate.ofInstant(invoice.issuedAt(), java.time.ZoneOffset.UTC).plusDays(14),
        invoice.total(),
        uuid(),
        revision);
    long first = random.nextLong(invoice.total() + 1);
    for (long amount : new long[] {first, invoice.total() - first}) {
      update(
          "INSERT INTO finance_invoice_line(id,invoice_id,room_id,room_type_id,service_month,kind,nights,month_days,quantity,exact_basis,rounded_amount,rounding_rule_version,assignment_revision,rent_revision,basis_refs_json) VALUES (?,?,?,?,'2025-01-01','RENT',1,31,1,'{}',?,'v1','a','r','{}')",
          uuid(),
          invoice.id(),
          uuid(),
          uuid(),
          amount);
    }
    post("ORIGINAL", invoice, invoice.total(), invoice.id(), 0, student);
    invoices.add(invoice);
  }

  private void adjust(Invoice invoice) throws SQLException {
    next();
    UUID id = uuid();
    UUID actor = uuid();
    long amount = random.nextInt(4) == 0 ? -invoice.total() / 2 : 1 + random.nextInt(40);
    update(
        "INSERT INTO finance_adjustment VALUES (?,?,?,'Random',?,?,'2025-01-01',?,?)",
        id,
        invoice.id(),
        amount,
        actor,
        Timestamp.from(time),
        uuid(),
        revision);
    post("ADJUSTMENT", invoice, amount, id, 0, actor);
  }

  /** A confirmed receipt; one in four is then reversed or moved to another invoice. */
  private void pay(Invoice invoice, long amount) throws SQLException {
    next();
    UUID receipt = uuid();
    UUID confirmed = uuid();
    action(confirmed, receipt, "CONFIRM", null, invoice, amount, null);
    if (random.nextInt(4) > 0) {
      return;
    }
    next();
    Invoice other = pick(invoices);
    boolean move = random.nextBoolean() && !other.equals(invoice);
    action(
        uuid(),
        receipt,
        move ? "MOVE" : "REVERSE",
        invoice,
        move ? other : null,
        amount,
        confirmed);
  }

  private void action(
      UUID id,
      UUID receipt,
      String kind,
      Invoice source,
      Invoice target,
      long amount,
      UUID corrects)
      throws SQLException {
    UUID actor = uuid();
    update(
        "INSERT INTO finance_payment_posting_action(id,receipt_id,kind,source_invoice_id,target_invoice_id,amount_vnd,corrects_action_id,expected_receipt_revision,actor_id,ledger_revision,posted_at) VALUES (?,?,?,?,?,?,?,'r',?,?,?)",
        id,
        receipt,
        kind,
        source == null ? null : source.id(),
        target == null ? null : target.id(),
        amount,
        corrects,
        actor,
        revision,
        Timestamp.from(time));
    if (source != null) {
      post("REVERSAL", source, amount, id, 0, actor);
    }
    if (target != null) {
      post("RECEIPT", target, -amount, id, 1, actor);
    }
  }

  private void post(String kind, Invoice invoice, long amount, UUID source, int ordinal, UUID actor)
      throws SQLException {
    update(
        "INSERT INTO finance_ledger_event VALUES (?,?,?,?,?,?,?,?,?)",
        uuid(),
        kind,
        amount,
        Timestamp.from(time),
        revision,
        ordinal,
        source,
        actor,
        invoice.id());
  }

  private void head() throws SQLException {
    update("UPDATE finance_publication_fence SET ledger_revision=? WHERE id=1", revision);
  }

  /** The time and revision of the next publication. Some share their time with the one before. */
  private Instant next() {
    revision++;
    time = time.plusSeconds(random.nextInt(5) == 0 ? 0 : random.nextInt(400_000));
    return time;
  }

  private UUID uuid() {
    return new UUID(random.nextLong(), random.nextLong());
  }

  private <T> T pick(List<T> values) {
    return values.get(random.nextInt(values.size()));
  }

  private void update(String sql, Object... values) throws SQLException {
    try (PreparedStatement s = connection.prepareStatement(sql)) {
      for (int i = 0; i < values.length; i++) {
        s.setObject(i + 1, values[i]);
      }
      s.executeUpdate();
    }
  }
}
