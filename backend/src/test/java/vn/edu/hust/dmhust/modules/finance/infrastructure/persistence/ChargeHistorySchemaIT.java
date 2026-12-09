package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.support.SharedPostgres;

class ChargeHistorySchemaIT {
  private record Fixture(
      JdbcTemplate jdbc,
      UUID actor,
      UUID invoice,
      UUID otherInvoice,
      UUID correction,
      UUID room,
      UUID roomType) {}

  private Fixture fixture() throws Exception {
    var ds =
        new DriverManagerDataSource(
            FinanceSchemaFixtureSupport.database(),
            SharedPostgres.CONTAINER.getUsername(),
            SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    UUID actor = UUID.randomUUID(), evidence = UUID.randomUUID(), correction = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,password_hash,created_at,updated_at) VALUES (?,?,'STUDENT','synthetic',now(),now())",
        actor,
        actor + "@example.invalid");
    jdbc.update(
        "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at) VALUES (?,'SYNTHETIC','Synthetic','PENDING',now(),now(),now())",
        actor);
    jdbc.update(
        "INSERT INTO finance_evidence(id,kind,content,sha256,size_bytes,media_type,actor_id,created_at,retention_held) VALUES (?,'CORRECTION',decode('01','hex'),?,1,'text/plain',?,now(),false)",
        evidence,
        "0".repeat(64),
        actor);
    jdbc.update(
        "INSERT INTO finance_source_correction(id,source_kind,source_id,previous_revision,corrected_revision,evidence_reference,reason,actor_id,recorded_at) VALUES (?,'READING',?,'1','2',?,'Synthetic correction',?,now())",
        correction,
        UUID.randomUUID(),
        evidence,
        actor);
    List<UUID> invoices = new ArrayList<>();
    tx.executeWithoutResult(s -> {
      for (int month = 10; month <= 11; month++) {
        UUID result = UUID.randomUUID(), revision = UUID.randomUUID(), invoice = UUID.randomUUID();
        jdbc.update(
            "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES (?,?,?,1,'ISSUED',?)",
            result,
            actor,
            LocalDate.of(2026, month, 1),
            revision);
        jdbc.update(
            "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,'ISSUED','{}','{}',now(),?)",
            revision,
            result,
            actor);
        jdbc.update(
            "INSERT INTO finance_invoice(id,month_result_id,reference,issued_at,due_date,original_total,basis_revision,issued_ledger_revision) VALUES (?,?,?,'2026-12-01T00:00Z','2026-12-01',100,?,1)",
            invoice,
            result,
            invoice.toString(),
            revision);
        invoices.add(invoice);
      }
    });
    var h = new HousingFixtures(jdbc);
    var date = LocalDate.of(2026, 1, 1);
    var type = h.roomType("Synthetic-" + actor, 1, 100, "ACTIVE", date);
    UUID room = h.room(h.building(1), "101", type, date);
    return new Fixture(
        jdbc, actor, invoices.getFirst(), invoices.getLast(), correction, room, type.id());
  }

  private void refuses(String state, org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
    assertThatThrownBy(action)
        .rootCause()
        .isInstanceOf(java.sql.SQLException.class)
        .extracting("SQLState")
        .isEqualTo(state);
  }

  @Test
  @Tag("AC-S2-F15-005-02")
  void immutableChargeLinesRequireActualMonthLengthAndKindSpecificSources() throws Exception {
    var f = fixture();
    String insert =
        "INSERT INTO finance_invoice_line(id,invoice_id,room_id,room_type_id,service_month,kind,nights,month_days,quantity,exact_basis,rounded_amount,rounding_rule_version,assignment_revision,rent_revision,basis_refs_json) VALUES (?,?,?,?,'2024-02-01','RENT',1,?,1,'{}',100,'v1','stay-rev','rent-rev','{}')";
    refuses(
        "23514", () -> f.jdbc.update(insert, UUID.randomUUID(), f.invoice, f.room, f.roomType, 28));
    f.jdbc.update(insert, UUID.randomUUID(), f.invoice, f.room, f.roomType, 29);
    refuses("23514", () -> f.jdbc.update("UPDATE finance_invoice_line SET rounded_amount=1"));
    refuses("23514", () -> f.jdbc.update("DELETE FROM finance_invoice_line"));
    String incompleteUtility = insert.replace("'RENT'", "'WATER'");
    refuses(
        "23514",
        () ->
            f.jdbc.update(incompleteUtility, UUID.randomUUID(), f.invoice, f.room, f.roomType, 29));
  }

  private void adjustment(Fixture f, UUID invoice) {
    f.jdbc.update(
        "INSERT INTO finance_adjustment(id,invoice_id,amount,reason,actor,posted_at,service_period,source_correction_identity,ledger_revision) VALUES (?,?,-10,'Synthetic correction',?,now(),'2026-11-01',?,2)",
        UUID.randomUUID(),
        invoice,
        f.actor,
        f.correction);
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("BR-RT-03")
  void correctionOriginMayAffectTwoInvoicesButOnlyOnceOnEach() throws Exception {
    var f = fixture();
    adjustment(f, f.invoice);
    adjustment(f, f.otherInvoice);
    refuses("23505", () -> adjustment(f, f.invoice));
    refuses("23514", () -> f.jdbc.update("UPDATE finance_adjustment SET amount=-1"));
    refuses("23514", () -> f.jdbc.update("DELETE FROM finance_adjustment"));
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_adjustment", Integer.class))
        .isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  void ledgerRetainsPostingCutAndImmutableSourceDeduplication() throws Exception {
    var f = fixture();
    UUID source = UUID.randomUUID();
    String insert =
        "INSERT INTO finance_ledger_event(id,invoice_id,kind,signed_amount,posted_at,ledger_revision,event_ordinal,source_id,actor_id) VALUES (?,?,'ORIGINAL',100,'2026-12-01T00:00Z',1,0,?,?)";
    f.jdbc.update(insert, UUID.randomUUID(), f.invoice, source, f.actor);
    refuses(
        "23505",
        () -> f.jdbc.update(insert, UUID.randomUUID(), f.invoice, UUID.randomUUID(), f.actor));
    refuses(
        "23505",
        () ->
            f.jdbc.update(
                insert.replace(",1,0,", ",2,0,"), UUID.randomUUID(), f.invoice, source, f.actor));
    refuses("23514", () -> f.jdbc.update("UPDATE finance_ledger_event SET signed_amount=1"));
    refuses("23514", () -> f.jdbc.update("DELETE FROM finance_ledger_event"));
    assertThat(
            f.jdbc.queryForObject(
                "SELECT sum(signed_amount) FROM finance_ledger_event WHERE posted_at <= '2026-11-30T23:59:59Z'",
                java.math.BigDecimal.class))
        .isNull();
    assertThat(
            f.jdbc.queryForObject(
                "SELECT sum(signed_amount) FROM finance_ledger_event WHERE posted_at <= '2026-12-01T00:00Z' AND ledger_revision<=1",
                java.math.BigDecimal.class))
        .isEqualByComparingTo("100");
  }

  @Test
  @Tag("AC-S2-F15-006-06")
  void outcomeStreamsHaveSeparatePositionsAndNullRecipientIsDeduplicated() throws Exception {
    var f = fixture();
    UUID source = UUID.randomUUID();
    String insert =
        "INSERT INTO finance_outcome(event_id,source_id,source_revision,owner,audience,type,posted_at,ledger_revision,stream,position,record_type,record_ref) VALUES (?,?,'1',?,'FINANCE',?,now(),1,?,?,'invoice','synthetic')";
    f.jdbc.update(insert, UUID.randomUUID(), source, f.actor, "INVOICE_ISSUED", "NOTICE", 1L);
    f.jdbc.update(
        insert, UUID.randomUUID(), source, f.actor, "FINANCIAL_READINESS_CHANGED", "READINESS", 1L);
    refuses(
        "23505",
        () ->
            f.jdbc.update(
                insert, UUID.randomUUID(), source, f.actor, "INVOICE_ISSUED", "NOTICE", 2L));
    refuses(
        "23514",
        () ->
            f.jdbc.update(
                insert,
                UUID.randomUUID(),
                UUID.randomUUID(),
                f.actor,
                "NO_CHARGE_RESULT",
                "INTERNAL",
                1L));
    f.jdbc.update(
        insert,
        UUID.randomUUID(),
        UUID.randomUUID(),
        f.actor,
        "NO_CHARGE_RESULT",
        "INTERNAL",
        null);
    refuses("23514", () -> f.jdbc.update("UPDATE finance_outcome SET position=2"));
    refuses("23514", () -> f.jdbc.update("DELETE FROM finance_outcome"));
  }
}
