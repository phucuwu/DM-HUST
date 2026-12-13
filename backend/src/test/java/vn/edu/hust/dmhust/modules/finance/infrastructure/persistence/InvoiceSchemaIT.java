package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.sql.SQLException;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class InvoiceSchemaIT {
  @Test
  @Tag("AC-S2-F15-006-03")
  @Tag("AC-S2-F15-006-04")
  void retainsOneImmutableOriginalAndRequiresOwnedCurrentRevision() throws Exception {
    var url = FinanceSchemaFixtureSupport.database();
    var student = UUID.randomUUID();
    var result = UUID.randomUUID();
    var revision = UUID.randomUUID();
    var invoice = UUID.randomUUID();
    try (var c = FinanceSchemaFixtureSupport.connect(url);
        var s = c.createStatement()) {
      s.executeUpdate(
          "INSERT INTO user_account(id,login_email,classification,password_hash,created_at,updated_at) VALUES ('"
              + student
              + "','"
              + student
              + "@example.invalid','STUDENT','synthetic',now(),now())");
      s.executeUpdate(
          "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at) VALUES ('"
              + student
              + "','SYNTHETIC','Synthetic','PENDING',now(),now(),now())");
      c.setAutoCommit(false);
      String parent =
          "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES ('"
              + result
              + "','"
              + student
              + "','2026-11-01',1,'ISSUED','"
              + revision
              + "')";
      s.executeUpdate(parent);
      assertThatThrownBy(c::commit)
          .isInstanceOf(SQLException.class)
          .extracting("SQLState")
          .isEqualTo("23503");
      c.rollback();
      s.executeUpdate(parent);
      s.executeUpdate(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES ('"
              + revision
              + "','"
              + result
              + "',1,'ISSUED','{}','{}',now(),'"
              + student
              + "')");
      c.commit();
      c.setAutoCommit(true);
      String invalidDue =
          "INSERT INTO finance_invoice(id,month_result_id,reference,issued_at,due_date,original_total,basis_revision,issued_ledger_revision) VALUES ('"
              + UUID.randomUUID()
              + "','"
              + result
              + "','INVALID-DUE','2026-12-01T17:00Z','2026-12-01',100,'"
              + revision
              + "',1)";
      assertThatThrownBy(() -> s.executeUpdate(invalidDue))
          .isInstanceOf(SQLException.class)
          .extracting("SQLState")
          .isEqualTo("23514");
      String zeroAmount =
          "INSERT INTO finance_invoice(id,month_result_id,reference,issued_at,due_date,original_total,basis_revision,issued_ledger_revision) VALUES ('"
              + UUID.randomUUID()
              + "','"
              + result
              + "','INVALID-ZERO','2026-12-01T17:00Z','2026-12-02',0,'"
              + revision
              + "',1)";
      assertThatThrownBy(() -> s.executeUpdate(zeroAmount))
          .isInstanceOf(SQLException.class)
          .extracting("SQLState")
          .isEqualTo("23514");
      String values =
          "'"
              + result
              + "','INV-SYNTHETIC','2026-12-01T17:00Z','2026-12-02',100,'"
              + revision
              + "',1";
      s.executeUpdate(
          "INSERT INTO finance_invoice(id,month_result_id,reference,issued_at,due_date,original_total,basis_revision,issued_ledger_revision) VALUES ('"
              + invoice
              + "',"
              + values
              + ")");
      assertThatThrownBy(() ->
              s.executeUpdate(
                  "INSERT INTO finance_invoice(id,month_result_id,reference,issued_at,due_date,original_total,basis_revision,issued_ledger_revision) VALUES ('"
                      + UUID.randomUUID()
                      + "',"
                      + values
                      + ")"))
          .isInstanceOf(SQLException.class)
          .extracting("SQLState")
          .isEqualTo("23505");
      for (String mutation :
          new String[] {
            "UPDATE finance_invoice SET original_total=1",
            "DELETE FROM finance_invoice",
            "UPDATE finance_month_result_revision SET basis_json='{}'",
            "DELETE FROM finance_month_result_revision"
          }) {
        assertThatThrownBy(() -> s.executeUpdate(mutation))
            .isInstanceOf(SQLException.class)
            .extracting("SQLState")
            .isEqualTo("23514");
      }
      try (var row =
          s.executeQuery("SELECT original_total FROM finance_invoice WHERE id='" + invoice + "'")) {
        assertThat(row.next()).isTrue();
        assertThat(row.getBigDecimal(1)).isEqualByComparingTo("100");
      }
    }
  }
}
