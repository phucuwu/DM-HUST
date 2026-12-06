package vn.edu.hust.dmhust.modules.notification.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.notification.support.AuditRows;
import vn.edu.hust.dmhust.modules.notification.support.NotificationIT;
import vn.edu.hust.dmhust.platform.audit.AuditQuery;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** S2-F17 T039, quickstart wave 1 scenarios 13 and 15: financial audit history. */
class AuditHistoryIT extends NotificationIT {

  @Autowired private AuditRecorder recorder;
  @Autowired private AuditQuery query;
  @Autowired private PlatformTransactionManager transactions;

  private AuditRows rows;

  @BeforeEach
  void rows() {
    rows = new AuditRows(recorder, query, new TransactionTemplate(transactions));
  }

  @Test
  @Tag("AC-S2-F17-008-01")
  void financeStaffFindEntriesByRecordAndTypeNewestFirst() throws Exception {
    Session finance = fx.staff(RoleCode.FINANCE_STAFF);
    String invoice = "INV-" + UUID.randomUUID();
    rows.write("FINANCE", "INVOICE_ISSUED", "INVOICE", invoice, Map.of("amount", 1), null);
    rows.write("FINANCE", "CHARGE_ADJUSTED", "INVOICE", invoice, Map.of("amount", 2), null);

    JsonNode all = data(search(finance, "FINANCE", "recordRef=" + invoice));
    JsonNode adjusted =
        data(search(finance, "FINANCE", "recordRef=" + invoice + "&eventType=CHARGE_ADJUSTED"));

    assertThat(all.get("items")).hasSize(2);
    assertThat(all.get("items").get(0).get("eventType").asText()).isEqualTo("CHARGE_ADJUSTED");
    assertThat(adjusted.get("items")).hasSize(1);
  }

  @Test
  @Tag("AC-S2-F17-008-02")
  void anEntryShowsItsContextAndItsCorrectionsBothWays() throws Exception {
    Session finance = fx.staff(RoleCode.FINANCE_STAFF);
    String invoice = "INV-" + UUID.randomUUID();
    UUID original =
        rows.write("FINANCE", "PAYMENT_CONFIRMED", "INVOICE", invoice, Map.of("paid", 400), null);
    UUID reversal =
        rows.write("FINANCE", "PAYMENT_REVERSED", "INVOICE", invoice, Map.of("paid", 0), original);

    JsonNode items = data(search(finance, "FINANCE", "recordRef=" + invoice)).get("items");

    JsonNode newest = items.get(0);
    JsonNode oldest = items.get(1);
    assertThat(newest.get("id").asText()).isEqualTo(reversal.toString());
    assertThat(newest.get("correctsId").asText()).isEqualTo(original.toString());
    assertThat(newest.get("actorRole").asText()).isEqualTo("SYNTHETIC_ROLE");
    assertThat(newest.get("effectiveAt").asText()).startsWith("2026-12-05T00:00");
    assertThat(newest.get("recordType").asText()).isEqualTo("INVOICE");
    assertThat(newest.get("after").get("paid").asInt()).isZero();
    assertThat(oldest.get("correctedBy").get(0).asText()).isEqualTo(reversal.toString());
  }

  @Test
  @Tag("AC-S2-F17-008-03")
  void financeStaffSeeFinancialEntriesOnlyAndOthersAreRefused() throws Exception {
    Session finance = fx.staff(RoleCode.FINANCE_STAFF);
    String ref = "REF-" + UUID.randomUUID();
    rows.write("FINANCE", "INVOICE_ISSUED", "INVOICE", ref, Map.of(), null);
    rows.write("RESIDENCY", "ROOM_ALLOCATED", "INVOICE", ref, Map.of(), null);

    JsonNode items = data(search(finance, "FINANCE", "recordRef=" + ref)).get("items");

    assertThat(items).hasSize(1);
    assertThat(items.get(0).get("domain").asText()).isEqualTo("FINANCE");
    assertThat(search(finance, "ACCOMMODATION", "").getStatus()).isEqualTo(403);
    assertThat(search(fx.staff(RoleCode.HOUSING_MANAGER), "FINANCE", "").getStatus())
        .isEqualTo(403);
    assertThat(search(fx.approved("audit-student"), "FINANCE", "").getStatus()).isEqualTo(403);
    assertThat(search(finance, "ACCOUNT", "").getStatus()).isEqualTo(400);
  }

  @Test
  @Tag("AC-S2-F17-008-05")
  void credentialsReceiptsAndProfileFilesNeverLeave() throws Exception {
    Session finance = fx.staff(RoleCode.FINANCE_STAFF);
    String ref = "SEC-" + UUID.randomUUID();
    rows.write(
        "FINANCE",
        "PAYMENT_CONFIRMED",
        "INVOICE",
        ref,
        Map.of(
            "paid", 1,
            "passwordHash", "x",
            "temporaryPassword", "x",
            "secret", "x",
            "receiptFile", "x",
            "evidenceFile", "x",
            "fileContent", "x"),
        null);

    JsonNode after =
        data(search(finance, "FINANCE", "recordRef=" + ref)).get("items").get(0).get("after");

    assertThat(after.propertyNames()).containsExactly("paid");
  }

  private MockHttpServletResponse search(Session session, String domain, String query)
      throws Exception {
    return get(
        "/api/audit-history?domain=" + domain + (query.isEmpty() ? "" : "&" + query), session);
  }
}
