package vn.edu.hust.dmhust.modules.notification.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;
import vn.edu.hust.dmhust.modules.identity.contract.AccountLifecycle;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.notification.support.DebtReportScenario;
import vn.edu.hust.dmhust.modules.notification.support.FakePostedBalanceQuery;
import vn.edu.hust.dmhust.modules.notification.support.NotificationIT;
import vn.edu.hust.dmhust.modules.notification.support.NotificationTestConfig;
import vn.edu.hust.dmhust.platform.audit.AuditQuery;
import vn.edu.hust.dmhust.platform.audit.AuditSearch;
import vn.edu.hust.dmhust.platform.audit.AuditSearchView;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** S2-F17 T031, quickstart wave 1 scenarios 10 to 12: the CSV export of a viewed report. */
class DebtReportExportIT extends NotificationIT {

  private static final FakePostedBalanceQuery BALANCES = NotificationTestConfig.BALANCES;
  private static final String REF = DebtReportScenario.REFERENCE.toString();
  private static final String BOM = "\uFEFF";

  @Autowired private AccountLifecycle lifecycle;
  @Autowired private AuditQuery auditQuery;

  private Session finance;

  @BeforeEach
  void freshBalances() {
    BALANCES.reset();
    finance = fx.staff(RoleCode.FINANCE_STAFF);
  }

  @Test
  @Tag("AC-S2-F17-007-01")
  void theCsvHoldsTheViewedRowsAndColumnsWithTheReferenceOnEachRow() throws Exception {
    Session owner = fx.approved("csv-label");
    DebtReportScenario s = DebtReportScenario.seed(BALANCES, "INV-0701", owner.accountId());
    String[] filters = {"reference=" + REF, "studentId=" + s.student(), "status=ALL"};
    JsonNode viewed = data(get(DebtReportIT.url(filters), finance));

    MockHttpServletResponse csv = export(viewed, filters);

    assertThat(csv.getStatus()).as(csv.getContentAsString()).isEqualTo(200);
    assertThat(csv.getContentType()).startsWith("text/csv");
    assertThat(csv.getHeader("Content-Disposition")).contains("attachment");
    String body = csv.getContentAsString(StandardCharsets.UTF_8);
    List<String> lines = List.of(body.split("\r\n"));
    assertThat(lines.get(0))
        .isEqualTo(
            BOM
                + "reference,invoiceRef,studentAccountId,studentId,studentName,billingMonth,"
                + "dueDate,originalCharges,"
                + "netAdjustments,adjustedCharges,netConfirmedReceipts,outstanding,credit");
    assertThat(lines).hasSize(1 + viewed.get("rows").size());
    for (int i = 0; i < viewed.get("rows").size(); i++) {
      JsonNode row = viewed.get("rows").get(i);
      assertThat(lines.get(i + 1))
          .isEqualTo(
              String.join(
                  ",",
                  REF,
                  row.get("invoiceRef").asText(),
                  row.get("studentAccountId").asText(),
                  row.get("studentId").asText(),
                  row.get("studentName").asText(),
                  row.get("billingMonth").asText(),
                  row.get("dueDate").asText(),
                  row.get("originalCharges").asText(),
                  row.get("netAdjustments").asText(),
                  row.get("adjustedCharges").asText(),
                  row.get("netConfirmedReceipts").asText(),
                  row.get("outstanding").asText(),
                  row.get("credit").asText()));
    }
    assertThat(lines.get(2)).startsWith(REF + ",INV-0701-A,").endsWith(",650000,0");
    Map<String, Object> label =
        jdbc.queryForMap(
            "SELECT student_id, full_name FROM student WHERE account_id = ?", owner.accountId());
    assertThat(lines.get(2))
        .contains(
            ","
                + owner.accountId()
                + ","
                + label.get("student_id")
                + ","
                + label.get("full_name")
                + ",");
  }

  /**
   * The CSV shows the student's current name, so a correction after the view is a changed result.
   */
  @Test
  @Tag("AC-S2-F17-007-02")
  void aStudentNameCorrectedAfterTheViewIsAChangedResult() throws Exception {
    Session owner = fx.approved("csv-renamed");
    DebtReportScenario s = DebtReportScenario.seed(BALANCES, "INV-0707", owner.accountId());
    String[] filters = {"reference=" + REF, "studentId=" + s.student()};
    JsonNode viewed = data(get(DebtReportIT.url(filters), finance));

    jdbc.update(
        "UPDATE student SET full_name = 'Corrected Name' WHERE account_id = ?", owner.accountId());

    MockHttpServletResponse changed = export(viewed, filters);
    assertThat(changed.getStatus()).isEqualTo(409);
    assertThat(code(changed)).isEqualTo("REPORT_CHANGED");
    JsonNode refreshed = data(get(DebtReportIT.url(filters), finance));
    MockHttpServletResponse csv = export(refreshed, filters);
    assertThat(csv.getStatus()).isEqualTo(200);
    assertThat(csv.getContentAsString(StandardCharsets.UTF_8)).contains(",Corrected Name,");
  }

  @Test
  @Tag("AC-S2-F17-007-02")
  void aChangedResultOrALostGrantIsRefusedAtExport() throws Exception {
    DebtReportScenario s = DebtReportScenario.seed(BALANCES, "INV-0702");
    String[] filters = {"reference=" + REF, "studentId=" + s.student()};
    JsonNode viewed = data(get(DebtReportIT.url(filters), finance));

    // A posting after the reference leaves the viewed result as it was.
    BALANCES.receive(s.invoiceA(), 1_000, Instant.parse("2026-11-05T00:00:00Z"));
    assertThat(export(viewed, filters).getStatus()).isEqualTo(200);

    // A receipt recorded now with a posting time before the reference changes it.
    BALANCES.receive(s.invoiceA(), 10_000, Instant.parse("2026-10-20T00:00:00Z"));
    MockHttpServletResponse changed = export(viewed, filters);
    assertThat(changed.getStatus()).isEqualTo(409);
    assertThat(code(changed)).isEqualTo("REPORT_CHANGED");
    assertThat(changed.getContentType()).doesNotStartWith("text/csv");
    assertThat(changed.getContentAsString()).doesNotContain("INV-0702");

    JsonNode refreshed = data(get(DebtReportIT.url(filters), finance));
    Session lost = fx.staff(RoleCode.FINANCE_STAFF);
    JsonNode viewedByLost = data(get(DebtReportIT.url(filters), lost));
    jdbc.update("DELETE FROM account_role WHERE account_id = ?", lost.accountId());
    assertThat(export(viewedByLost, filters, lost).getStatus()).isEqualTo(403);
    Session gone = fx.staff(RoleCode.FINANCE_STAFF);
    JsonNode viewedByGone = data(get(DebtReportIT.url(filters), gone));
    lifecycle.deactivate(fx.administrator().accountId(), gone.accountId(), "Left the office");
    assertThat(export(viewedByGone, filters, gone).getStatus()).isEqualTo(401);
    assertThat(export(refreshed, filters).getStatus()).isEqualTo(200);
    MockHttpServletResponse missing =
        get("/api/finance/debt-report.csv?studentId=" + s.student(), finance);
    assertThat(missing.getStatus()).isEqualTo(400);
    assertThat(exports(s.student())).isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F17-007-03")
  void aFlaggedResultIsNotExported() throws Exception {
    DebtReportScenario s = DebtReportScenario.seed(BALANCES, "INV-0703");
    BALANCES.markIncomplete(s.invoiceA(), SourceProblem.INCONSISTENT);
    String[] filters = {"reference=" + REF, "studentId=" + s.student()};
    JsonNode viewed = data(get(DebtReportIT.url(filters), finance));
    assertThat(viewed.get("flags")).isNotEmpty();

    MockHttpServletResponse csv = export(viewed, filters);

    assertThat(csv.getStatus()).isEqualTo(409);
    assertThat(code(csv)).isEqualTo("REPORT_INCOMPLETE");
    assertThat(csv.getContentAsString()).doesNotContain("INV-0703");
    assertThat(exports(s.student())).isZero();
  }

  @Test
  @Tag("AC-S2-F17-007-04")
  void oneAuditEntryRecordsExporterReferenceFiltersAndCountsWithoutAmounts() throws Exception {
    DebtReportScenario s = DebtReportScenario.seed(BALANCES, "INV-0704");
    String[] filters = {
      "reference=" + REF, "studentId=" + s.student(), "status=ALL", "billingMonth=2026-10"
    };
    JsonNode viewed = data(get(DebtReportIT.url(filters), finance));

    assertThat(export(viewed, filters).getStatus()).isEqualTo(200);

    List<Map<String, Object>> entries =
        jdbc.queryForList(
            "SELECT actor_account_id, target_type, target_id, outcome, new_values::text AS v"
                + " FROM audit_event WHERE event_type = 'DEBT_REPORT_EXPORTED'"
                + " AND new_values->>'studentAccountId' = ?",
            s.student().toString());
    assertThat(entries).hasSize(1);
    Map<String, Object> entry = entries.get(0);
    assertThat(entry.get("actor_account_id")).isEqualTo(finance.accountId());
    assertThat(entry.get("target_type")).isEqualTo("DEBT_REPORT");
    assertThat(entry.get("target_id")).isEqualTo(viewed.get("resultFingerprint").asText());
    String values = (String) entry.get("v");
    JsonNode v = json.readTree(values);
    assertThat(v.get("reference").asText()).isEqualTo(REF);
    assertThat(v.get("billingMonth").asText()).isEqualTo("2026-10");
    assertThat(v.get("status").get(0).asText()).isEqualTo("ALL");
    assertThat(v.get("rowCount").asInt()).isEqualTo(1);
    assertThat(v.get("studentCount").asInt()).isEqualTo(1);
    assertThat(values)
        .doesNotContain("1000000")
        .doesNotContain("650000")
        .doesNotContain("400000")
        .doesNotContain("50000");
  }

  private MockHttpServletResponse export(JsonNode viewed, String[] filters) throws Exception {
    return export(viewed, filters, finance);
  }

  private MockHttpServletResponse export(JsonNode viewed, String[] filters, Session session)
      throws Exception {
    String query =
        String.join("&", filters) + "&fingerprint=" + viewed.get("resultFingerprint").asText();
    return get("/api/finance/debt-report.csv?" + query, session);
  }

  private long exports(UUID student) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM audit_event WHERE event_type = 'DEBT_REPORT_EXPORTED'"
            + " AND new_values->>'studentAccountId' = ?",
        Long.class,
        student.toString());
  }

  @Test
  @Tag("AC-S2-F17-007-04")
  void theExportEntryIsFoundByTheFinancialAuditHistorySearch() throws Exception {
    DebtReportScenario s = DebtReportScenario.seed(BALANCES, "INV-0704-S");
    String[] filters = {"reference=" + REF, "studentId=" + s.student()};
    JsonNode viewed = data(get(DebtReportIT.url(filters), finance));
    String fingerprint = viewed.get("resultFingerprint").asText();

    assertThat(export(viewed, filters).getStatus()).isEqualTo(200);

    Page<AuditSearchView> found =
        auditQuery.search(
            new AuditSearch(
                Set.of("FINANCE"),
                "DEBT_REPORT",
                fingerprint,
                "DEBT_REPORT_EXPORTED",
                finance.accountId(),
                null,
                null,
                null,
                0,
                10));
    assertThat(found.getContent()).hasSize(1);
    AuditSearchView entry = found.getContent().get(0);
    assertThat(entry.domain()).isEqualTo("FINANCE");
    assertThat(entry.actorRole()).isEqualTo("FINANCE_STAFF");
    assertThat(entry.newValues().get("reference")).isEqualTo(REF);
  }

  @Test
  @Tag("AC-S2-F17-007-01")
  void anAmountBeyondALongIsExportedExactly() throws Exception {
    BigInteger huge = new BigInteger("100000000000000000000");
    java.util.UUID student = java.util.UUID.randomUUID();
    BALANCES.issue(
        "INV-0701-HUGE",
        student,
        DebtReportScenario.OCTOBER,
        DebtReportScenario.DUE_A,
        huge,
        Instant.parse("2026-10-01T00:00:00Z"));
    String[] filters = {"reference=" + REF, "studentId=" + student};
    JsonNode viewed = data(get(DebtReportIT.url(filters), finance));

    MockHttpServletResponse csv = export(viewed, filters);

    assertThat(csv.getStatus()).as(csv.getContentAsString()).isEqualTo(200);
    assertThat(csv.getContentAsString(StandardCharsets.UTF_8))
        .contains(",100000000000000000000,0,100000000000000000000,0,100000000000000000000,0\r\n");
  }
}
