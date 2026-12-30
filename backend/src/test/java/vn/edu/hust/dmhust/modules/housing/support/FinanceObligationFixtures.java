package vn.edu.hust.dmhust.modules.housing.support;

import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Kind;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Posting;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PublicationWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.support.VerifiedReceiptFixtures;

/**
 * Generated Finance obligations written as the schema stores them, for the housing tests of the
 * generated-obligation guard (record 29). Same shapes as {@code GeneratedObligationGuardIT}.
 */
public final class FinanceObligationFixtures {

  private static final Instant ISSUE = Instant.parse("2027-02-02T00:00:00Z");
  private static final LocalDate DUE = LocalDate.of(2027, 3, 1);

  private final JdbcTemplate jdbc;
  private final TransactionTemplate tx;
  private final PublicationWriteRepositoryAdapter publisher;

  public FinanceObligationFixtures(JdbcTemplate jdbc, PlatformTransactionManager transactions) {
    this.jdbc = jdbc;
    this.tx = new TransactionTemplate(transactions);
    this.publisher = new PublicationWriteRepositoryAdapter(new NamedParameterJdbcTemplate(jdbc));
  }

  /** An issued, unpaid original invoice with one rent line of the room and type. */
  public UUID issue(UUID student, LocalDate month, UUID room, UUID roomType) {
    return tx.execute(s -> {
      long next =
          jdbc.queryForObject(
              "SELECT ledger_revision+1 FROM finance_publication_fence WHERE id=1", Long.class);
      UUID result = UUID.randomUUID(), revision = UUID.randomUUID(), invoice = UUID.randomUUID();
      jdbc.update(
          "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,"
              + "current_revision_id) VALUES (?,?,?,1,'ISSUED',?)",
          result,
          student,
          month,
          revision);
      jdbc.update(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,"
              + "source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,'ISSUED','{}','{}',?,?)",
          revision,
          result,
          Timestamp.from(ISSUE),
          student);
      jdbc.update(
          "INSERT INTO finance_invoice(id,month_result_id,reference,issued_at,due_date,"
              + "original_total,basis_revision,issued_ledger_revision)"
              + " VALUES (?,?,?,?,?,100,?,?)",
          invoice,
          result,
          invoice.toString(),
          Timestamp.from(ISSUE),
          DUE,
          revision,
          next);
      jdbc.update(
          "INSERT INTO finance_invoice_line(id,invoice_id,room_id,room_type_id,service_month,kind,"
              + "nights,month_days,quantity,exact_basis,rounded_amount,rounding_rule_version,"
              + "assignment_revision,rent_revision,basis_refs_json) VALUES (?,?,?,?,?,'RENT',1,?,1,"
              + "'{}',100,'v1','synthetic-residency-revision','synthetic-rent-revision','{}')",
          UUID.randomUUID(),
          invoice,
          room,
          roomType,
          month,
          month.lengthOfMonth());
      lock(student, invoice);
      publisher.publish(
          List.of(posting(invoice, Kind.ORIGINAL, 100, invoice, student)), List.of(), ISSUE);
      return invoice;
    });
  }

  /** A receipt that settles the invoice: the obligation is paid. */
  public void pay(UUID student, UUID invoice) {
    tx.executeWithoutResult(s -> {
      lock(student, invoice);
      UUID leg = UUID.randomUUID();
      publisher.publish(
          List.of(
              new Posting(
                  leg,
                  invoice,
                  Kind.RECEIPT,
                  BigInteger.valueOf(-100),
                  UUID.randomUUID(),
                  student)),
          List.of(),
          ISSUE.plusSeconds(60));
      VerifiedReceiptFixtures.retain(jdbc, leg);
    });
  }

  /** A committed NO_CHARGE result whose retained basis names the room and type. */
  public UUID noCharge(UUID student, LocalDate month, UUID room, UUID roomType) {
    return noCharge(
        student,
        month,
        """
        {"version":"F15-SOURCE-ADMISSION-v1","sourceFingerprint":"synthetic","sources":{},
         "lines":[{"roomId":"%s","roomTypeId":"%s","serviceMonth":"%s","kind":"RENT"}],
         "totalVnd":"0"}
        """
            .formatted(room, roomType, month));
  }

  /** A committed NO_CHARGE result of an empty calculation: its basis names no room. */
  public UUID noChargeWithoutRooms(UUID student, LocalDate month) {
    return noCharge(
        student,
        month,
        """
        {"version":"F15-SOURCE-ADMISSION-v1","sourceFingerprint":"synthetic","sources":{},
         "lines":[],"totalVnd":"0"}
        """);
  }

  private UUID noCharge(UUID student, LocalDate month, String basis) {
    return tx.execute(s -> {
      UUID result = UUID.randomUUID(), revision = UUID.randomUUID();
      jdbc.update(
          "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,"
              + "current_revision_id) VALUES (?,?,?,1,'NO_CHARGE',?)",
          result,
          student,
          month,
          revision);
      jdbc.update(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,"
              + "source_coverage_json,recorded_at,actor_id)"
              + " VALUES (?,?,1,'NO_CHARGE',CAST(? AS jsonb),'{}',?,?)",
          revision,
          result,
          basis,
          Timestamp.from(ISSUE),
          student);
      return result;
    });
  }

  /** Row counts of every Finance table the guard could touch, and the ledger head. */
  public List<Long> counts() {
    var out = new ArrayList<Long>();
    for (var table :
        List.of(
            "finance_ledger_event",
            "finance_outcome",
            "finance_month_result",
            "finance_month_result_revision",
            "finance_invoice",
            "finance_invoice_line",
            "finance_student_guard")) {
      out.add(jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class));
    }
    out.add(
        jdbc.queryForObject(
            "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class));
    return out;
  }

  private void lock(UUID student, UUID invoice) {
    jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR KEY SHARE", student);
    jdbc.queryForList("SELECT id FROM finance_invoice WHERE id=? FOR UPDATE", invoice);
  }

  private static Posting posting(UUID invoice, Kind kind, long amount, UUID source, UUID actor) {
    return new Posting(UUID.randomUUID(), invoice, kind, BigInteger.valueOf(amount), source, actor);
  }
}
