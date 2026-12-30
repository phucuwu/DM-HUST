package vn.edu.hust.dmhust.modules.notification.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.notification.support.DebtReportScenario;
import vn.edu.hust.dmhust.modules.notification.support.FakePostedBalanceQuery;
import vn.edu.hust.dmhust.modules.notification.support.NotificationIT;
import vn.edu.hust.dmhust.modules.notification.support.NotificationTestConfig;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * S2-F17 T026, quickstart wave 1 scenarios 8 to 10: the Finance debt report over HTTP, on C's
 * balances as the test double ({@code DebtReportPostedBalanceIT} runs C's real implementation).
 */
class DebtReportIT extends NotificationIT {

  private static final FakePostedBalanceQuery BALANCES = NotificationTestConfig.BALANCES;
  private static final String REF = DebtReportScenario.REFERENCE.toString();

  private Session finance;

  @BeforeEach
  void freshBalances() {
    BALANCES.reset();
    finance = fx.staff(RoleCode.FINANCE_STAFF);
  }

  @Test
  @Tag("AC-S2-F17-006-01")
  void theReportHasOneRowPerIssuedInvoiceWithItsColumnsAndIsLabelled() throws Exception {
    DebtReportScenario s = DebtReportScenario.seed(BALANCES, "INV-0601");
    BALANCES.issue(
        "INV-0601-LATER",
        s.student(),
        YearMonth.of(2026, 11),
        LocalDate.of(2026, 11, 15),
        300_000,
        Instant.parse("2026-11-01T00:00:01Z"));

    MockHttpServletResponse response =
        get(url("reference=" + REF, "studentId=" + s.student(), "status=ALL"), finance);

    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    JsonNode data = data(response);
    assertThat(data.get("reference").asText()).isEqualTo(REF);
    assertThat(data.get("coverage").get("complete").asBoolean()).isTrue();
    assertThat(data.get("coverage").get("invoiceCount").asLong()).isEqualTo(2);
    assertThat(data.get("filters").get("studentId").asText()).isEqualTo(s.student().toString());
    assertThat(data.get("filters").get("status").get(0).asText()).isEqualTo("ALL");
    assertThat(data.get("filters").get("billingMonth").isNull()).isTrue();
    assertThat(refs(data)).containsExactly("INV-0601-B", "INV-0601-A");
    JsonNode a = data.get("rows").get(1);
    assertThat(a.get("studentAccountId").asText()).isEqualTo(s.student().toString());
    assertThat(a.get("billingMonth").asText()).isEqualTo("2026-10");
    assertThat(a.get("dueDate").asText()).isEqualTo("2026-10-15");
    assertThat(a.get("originalCharges").asLong()).isEqualTo(1_000_000);
    assertThat(a.get("netAdjustments").asLong()).isEqualTo(50_000);
    assertThat(a.get("adjustedCharges").asLong()).isEqualTo(1_050_000);
    assertThat(a.get("netConfirmedReceipts").asLong()).isEqualTo(400_000);
    assertThat(a.get("outstanding").asLong()).isEqualTo(650_000);
    assertThat(a.get("credit").asLong()).isZero();
    assertThat(data.get("resultFingerprint").asText()).hasSize(64);
    assertThat(get(url("studentId=" + s.student()), fx.staff(RoleCode.HOUSING_MANAGER)).getStatus())
        .isEqualTo(403);
  }

  /**
   * Each row names its student's Student ID and full name from S2-F12's label contract (record 34
   * lets 2.08 read {@code student.contract.StudentLabels}); a student without a known label shows
   * neither. Without a reference the report is taken now.
   */
  @Test
  @Tag("AC-S2-F17-006-01")
  void rowsNameTheStudentsIdAndNameAndTheReferenceDefaultsToNow() throws Exception {
    Session owner = fx.approved("dr-label");
    DebtReportScenario known = DebtReportScenario.seed(BALANCES, "INV-LBL", owner.accountId());
    DebtReportScenario unknown = DebtReportScenario.seed(BALANCES, "INV-NOLBL");
    Instant before = Instant.now();

    JsonNode labelled = data(get(url("studentId=" + known.student(), "status=ALL"), finance));
    JsonNode unlabelled = data(get(url("studentId=" + unknown.student(), "status=ALL"), finance));

    Map<String, Object> label =
        jdbc.queryForMap(
            "SELECT student_id, full_name FROM student WHERE account_id = ?", owner.accountId());
    assertThat(labelled.get("rows")).hasSize(2);
    for (JsonNode row : labelled.get("rows")) {
      assertThat(row.get("studentAccountId").asText()).isEqualTo(owner.accountId().toString());
      assertThat(row.get("studentId").asText()).isEqualTo(label.get("student_id"));
      assertThat(row.get("studentName").asText()).isEqualTo(label.get("full_name"));
    }
    assertThat(unlabelled.get("rows")).hasSize(2);
    for (JsonNode row : unlabelled.get("rows")) {
      assertThat(row.get("studentId").isNull()).isTrue();
      assertThat(row.get("studentName").isNull()).isTrue();
    }
    assertThat(Instant.parse(labelled.get("reference").asText()))
        .as("the reference defaults to now")
        .isBetween(before.minusSeconds(1), Instant.now());
  }

  @Test
  @Tag("AC-S2-F17-006-02")
  void onlyPostingsAtOrBeforeTheReferenceCountAndALaterReversalIsIgnored() throws Exception {
    DebtReportScenario s = DebtReportScenario.seed(BALANCES, "INV-0602");
    // The Pending 200,000 VND claim of the example is never posted, so it changes nothing.
    BALANCES.receive(s.invoiceA(), 100_000, Instant.parse("2026-11-10T00:00:00Z"));
    BALANCES.reverse(s.invoiceA(), 100_000, Instant.parse("2026-11-12T00:00:00Z"));

    JsonNode atExample = report("2026-11-01T00:00:00Z", s.student());
    JsonNode afterReceipt = report("2026-11-11T00:00:00Z", s.student());
    JsonNode afterReversal = report("2026-11-13T00:00:00Z", s.student());

    assertThat(row(atExample, "INV-0602-A").get("outstanding").asLong()).isEqualTo(650_000);
    JsonNode late = row(afterReceipt, "INV-0602-A");
    assertThat(late.get("outstanding").asLong()).isEqualTo(550_000);
    assertThat(late.get("netConfirmedReceipts").asLong()).isEqualTo(500_000);
    assertThat(late.get("billingMonth").asText()).isEqualTo("2026-10");
    assertThat(row(afterReversal, "INV-0602-A").get("outstanding").asLong()).isEqualTo(650_000);
    assertThat(
            data(get(url("reference=2026-09-30T00:00:00Z", "studentId=" + s.student()), finance))
                .get("totals")
                .get("outstanding")
                .asLong())
        .isZero();
  }

  @Test
  @Tag("AC-S2-F17-006-03")
  void theStudentTotalCountsOnlyPositiveOutstandingAndOverdueUsesTheDueDate() throws Exception {
    DebtReportScenario s = DebtReportScenario.seed(BALANCES, "INV-0603");
    UUID dueToday =
        BALANCES.issue(
            "INV-0603-C",
            s.student(),
            YearMonth.of(2026, 11),
            LocalDate.of(2026, 11, 1),
            70_000,
            Instant.parse("2026-10-20T00:00:00Z"));

    JsonNode data = report(REF, s.student());

    JsonNode student = data.get("studentTotals").get(0);
    assertThat(data.get("studentTotals")).hasSize(1);
    assertThat(student.get("studentAccountId").asText()).isEqualTo(s.student().toString());
    assertThat(student.get("outstanding").asLong()).isEqualTo(720_000);
    assertThat(student.get("credit").asLong()).isEqualTo(20_000);
    assertThat(data.get("totals").get("outstanding").asLong()).isEqualTo(720_000);
    assertThat(data.get("totals").get("credit").asLong()).isEqualTo(20_000);
    // 1 November 07:00 in Vietnam: invoice C is due today, invoice A is past its due date.
    assertThat(data.get("totals").get("overdue").asLong()).isEqualTo(650_000);
    // 2 November 01:00 in Vietnam: invoice C became overdue at the end of its due date.
    JsonNode nextDay = report("2026-11-01T18:00:00Z", s.student());
    assertThat(nextDay.get("totals").get("overdue").asLong()).isEqualTo(720_000);
    assertThat(BALANCES.balance(dueToday, DebtReportScenario.REFERENCE))
        .isEqualTo(BigInteger.valueOf(70_000));
  }

  @Test
  @Tag("AC-S2-F17-006-04")
  void filtersByStudentMonthAndStatusDefaultToOutstanding() throws Exception {
    DebtReportScenario s = DebtReportScenario.seed(BALANCES, "INV-0604");
    UUID settled =
        BALANCES.issue(
            "INV-0604-D",
            s.student(),
            DebtReportScenario.OCTOBER,
            LocalDate.of(2026, 10, 15),
            90_000,
            Instant.parse("2026-10-01T00:00:00Z"));
    BALANCES.receive(settled, 90_000, Instant.parse("2026-10-02T00:00:00Z"));
    DebtReportScenario other = DebtReportScenario.seed(BALANCES, "INV-0604-OTHER");
    String student = "studentId=" + s.student();

    JsonNode byDefault = data(get(url("reference=" + REF, student), finance));
    assertThat(refs(byDefault)).containsExactly("INV-0604-A");
    assertThat(byDefault.get("filters").get("status").get(0).asText()).isEqualTo("OUTSTANDING");
    assertThat(byDefault.get("totals").get("credit").asLong()).isZero();
    assertThat(refs(data(get(url("reference=" + REF, student, "status=CREDIT"), finance))))
        .containsExactly("INV-0604-B");
    assertThat(refs(data(get(url("reference=" + REF, student, "status=SETTLED"), finance))))
        .containsExactly("INV-0604-D");
    JsonNode both =
        data(get(url("reference=" + REF, student, "status=OUTSTANDING", "status=CREDIT"), finance));
    assertThat(refs(both)).containsExactly("INV-0604-B", "INV-0604-A");
    assertThat(both.get("totals").get("outstanding").asLong()).isEqualTo(650_000);
    assertThat(both.get("totals").get("credit").asLong()).isEqualTo(20_000);
    JsonNode october =
        data(get(url("reference=" + REF, student, "status=ALL", "billingMonth=2026-10"), finance));
    assertThat(refs(october)).containsExactlyInAnyOrder("INV-0604-A", "INV-0604-D");
    JsonNode everyone = data(get(url("reference=" + REF), finance));
    assertThat(refs(everyone)).containsExactlyInAnyOrder("INV-0604-A", "INV-0604-OTHER-A");
    assertThat(everyone.get("totals").get("outstanding").asLong()).isEqualTo(1_300_000);
    assertThat(other.student()).isNotEqualTo(s.student());
    MockHttpServletResponse invalid = get(url("status=OVERDUE"), finance);
    assertThat(invalid.getStatus()).isEqualTo(400);
    assertThat(code(invalid)).isEqualTo("VALIDATION_FAILED");
  }

  @Test
  @Tag("AC-S2-F17-006-05")
  void theTotalsEqualTheRowSumsAndEachRowEqualsTheBalance() throws Exception {
    DebtReportScenario s = DebtReportScenario.seed(BALANCES, "INV-0605");
    DebtReportScenario t = DebtReportScenario.seed(BALANCES, "INV-0605-T");

    JsonNode data = data(get(url("reference=" + REF, "status=ALL", "size=1"), finance));
    List<JsonNode> rows = new ArrayList<>();
    for (int page = 0; page < data.get("totalPages").asInt(); page++) {
      data(get(url("reference=" + REF, "status=ALL", "size=1", "page=" + page), finance))
          .get("rows")
          .forEach(rows::add);
    }

    assertThat(rows).hasSize(4);
    long outstanding = rows.stream().mapToLong(r -> r.get("outstanding").asLong()).sum();
    long credit = rows.stream().mapToLong(r -> r.get("credit").asLong()).sum();
    assertThat(data.get("totals").get("outstanding").asLong()).isEqualTo(outstanding);
    assertThat(data.get("totals").get("credit").asLong()).isEqualTo(credit);
    for (UUID invoice : List.of(s.invoiceA(), s.invoiceB(), t.invoiceA(), t.invoiceB())) {
      long balance = BALANCES.balance(invoice, DebtReportScenario.REFERENCE).longValueExact();
      assertThat(rows)
          .anySatisfy(r ->
              assertThat(r.get("outstanding").asLong() - r.get("credit").asLong())
                  .isEqualTo(balance));
    }
    assertThat(data.get("flags")).isEmpty();
  }

  @Test
  @Tag("AC-S2-F17-006-06")
  void anIncompleteOrUnreconciledResultIsFlaggedWithoutAFinalTotal() throws Exception {
    DebtReportScenario s = DebtReportScenario.seed(BALANCES, "INV-0606");
    BALANCES.markIncomplete(s.invoiceB(), SourceProblem.MISSING);

    JsonNode incomplete = data(get(url("reference=" + REF, "studentId=" + s.student()), finance));

    assertThat(incomplete.get("coverage").get("complete").asBoolean()).isFalse();
    assertThat(incomplete.get("coverage").get("reasons").get(0).asText()).isEqualTo("MISSING");
    assertThat(incomplete.get("totals").get("outstanding").isNull()).isTrue();
    assertThat(incomplete.get("totals").get("overdue").isNull()).isTrue();
    assertThat(incomplete.get("totals").get("credit").isNull()).isTrue();
    assertThat(incomplete.get("studentTotals").get(0).get("outstanding").isNull()).isTrue();
    JsonNode flagged = row(incomplete, "INV-0606-B");
    assertThat(flagged.get("outstanding").isNull()).isTrue();
    assertThat(flags(incomplete)).contains("INVOICE|INV-0606-B|INCOMPLETE", "REPORT||INCOMPLETE");

    UUID empty = UUID.randomUUID();
    JsonNode none = data(get(url("reference=" + REF, "studentId=" + empty), finance));
    assertThat(none.get("rows")).isEmpty();
    assertThat(none.get("flags")).isEmpty();
    assertThat(none.get("totals").get("outstanding").asLong()).isZero();

    BALANCES.reset();
    DebtReportScenario u = DebtReportScenario.seed(BALANCES, "INV-0606-U");
    BALANCES.skewTotals(true);
    JsonNode unreconciled = data(get(url("reference=" + REF, "studentId=" + u.student()), finance));
    assertThat(flags(unreconciled)).containsExactly("REPORT||UNRECONCILED");
    assertThat(unreconciled.get("totals").get("outstanding").isNull()).isTrue();
  }

  private JsonNode report(String reference, UUID student) throws Exception {
    MockHttpServletResponse response =
        get(url("reference=" + reference, "studentId=" + student, "status=ALL"), finance);
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    return data(response);
  }

  static String url(String... params) {
    return "/api/finance/debt-report" + (params.length == 0 ? "" : "?" + String.join("&", params));
  }

  static List<String> refs(JsonNode data) {
    List<String> refs = new ArrayList<>();
    data.get("rows").forEach(r -> refs.add(r.get("invoiceRef").asText()));
    return refs;
  }

  private static JsonNode row(JsonNode data, String invoiceRef) {
    for (JsonNode r : data.get("rows")) {
      if (r.get("invoiceRef").asText().equals(invoiceRef)) {
        return r;
      }
    }
    throw new AssertionError("No row " + invoiceRef);
  }

  private static List<String> flags(JsonNode data) {
    List<String> flags = new ArrayList<>();
    data.get("flags")
        .forEach(f ->
            flags.add(
                f.get("scope").asText()
                    + "|"
                    + (f.get("invoiceRef").isNull() ? "" : f.get("invoiceRef").asText())
                    + "|"
                    + f.get("problem").asText()));
    return flags;
  }

  @Test
  @Tag("AC-S2-F17-006-01")
  @Tag("AC-S2-F17-006-05")
  void amountsBeyondALongKeepTheirExactValueInRowsAndTotals() throws Exception {
    // 2.06 keeps amounts as numeric(28,0); this one is above Long.MAX_VALUE.
    BigInteger huge = new BigInteger("100000000000000000000");
    UUID student = UUID.randomUUID();
    BALANCES.issue(
        "INV-HUGE-1",
        student,
        DebtReportScenario.OCTOBER,
        DebtReportScenario.DUE_A,
        huge,
        Instant.parse("2026-10-01T00:00:00Z"));
    BALANCES.issue(
        "INV-HUGE-2",
        student,
        DebtReportScenario.OCTOBER,
        DebtReportScenario.DUE_A,
        huge,
        Instant.parse("2026-10-01T00:00:00Z"));

    MockHttpServletResponse response =
        get(url("reference=" + REF, "studentId=" + student), finance);

    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    JsonNode data = data(response);
    assertThat(data.get("rows").get(0).get("originalCharges").isIntegralNumber()).isTrue();
    assertThat(data.get("rows").get(0).get("outstanding").bigIntegerValue()).isEqualTo(huge);
    BigInteger twice = huge.add(huge);
    assertThat(data.get("totals").get("outstanding").bigIntegerValue()).isEqualTo(twice);
    assertThat(data.get("totals").get("overdue").bigIntegerValue()).isEqualTo(twice);
    assertThat(data.get("studentTotals").get(0).get("outstanding").bigIntegerValue())
        .isEqualTo(twice);
  }
}
