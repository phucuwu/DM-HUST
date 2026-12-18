package vn.edu.hust.dmhust.modules.notification.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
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
  void financeStaffFindEntriesByRecordTypeActorAndTimeNewestFirst() throws Exception {
    Session finance = fx.staff(RoleCode.FINANCE_STAFF);
    String invoice = "INV-" + UUID.randomUUID();
    rows.write("FINANCE", "INVOICE_ISSUED", "INVOICE", invoice, Map.of("amount", 1), null);
    rows.write("FINANCE", "CHARGE_ADJUSTED", "INVOICE", invoice, Map.of("amount", 2), null);

    JsonNode all = data(search(finance, "FINANCE", "recordType=INVOICE&recordRef=" + invoice));
    JsonNode adjusted =
        data(search(finance, "FINANCE", "recordRef=" + invoice + "&eventType=CHARGE_ADJUSTED"));
    JsonNode newest = all.get("items").get(0);
    JsonNode byActor =
        data(
            search(
                finance,
                "FINANCE",
                "recordRef=" + invoice + "&actorId=" + newest.get("actorId").asText()));
    String at = newest.get("recordedAt").asText();
    JsonNode fromNewest = data(search(finance, "FINANCE", "recordRef=" + invoice + "&from=" + at));
    JsonNode beforeNewest = data(search(finance, "FINANCE", "recordRef=" + invoice + "&to=" + at));

    assertThat(all.get("items")).hasSize(2);
    assertThat(all.get("hasMore").asBoolean()).isFalse();
    assertThat(all.get("nextCursor").isNull()).isTrue();
    assertThat(newest.get("eventType").asText()).isEqualTo("CHARGE_ADJUSTED");
    assertThat(adjusted.get("items")).hasSize(1);
    assertThat(byActor.get("items")).hasSize(1);
    assertThat(byActor.get("items").get(0).get("eventType").asText()).isEqualTo("CHARGE_ADJUSTED");
    assertThat(fromNewest.get("items"))
        .extracting(i -> i.get("eventType").asText())
        .contains("CHARGE_ADJUSTED");
    assertThat(beforeNewest.get("items"))
        .extracting(i -> i.get("eventType").asText())
        .doesNotContain("CHARGE_ADJUSTED");
  }

  @Test
  @Tag("AC-S2-F17-008-01")
  void financePagesFollowTheCursorWithoutSkippingOrRepeating() throws Exception {
    Session finance = fx.staff(RoleCode.FINANCE_STAFF);
    String invoice = "INV-" + UUID.randomUUID();
    rows.writeMany("FINANCE", "CHARGE_ADJUSTED", "INVOICE", invoice, 25);
    List<UUID> expected = rows.ids(Set.of("FINANCE"), "INVOICE", invoice);

    List<UUID> seen = new ArrayList<>();
    String cursor = null;
    do {
      JsonNode page =
          data(
              search(
                  finance,
                  "FINANCE",
                  "recordRef="
                      + invoice
                      + "&size=10"
                      + (cursor == null ? "" : "&cursor=" + cursor)));
      page.get("items").forEach(i -> seen.add(UUID.fromString(i.get("id").asText())));
      cursor = page.get("nextCursor").isNull() ? null : page.get("nextCursor").asText();
    } while (cursor != null);

    assertThat(seen).containsExactlyElementsOf(expected).hasSize(25);
    assertThat(search(finance, "FINANCE", "cursor=not-a-cursor").getStatus()).isEqualTo(400);
    assertThat(search(finance, "FINANCE", "size=101").getStatus()).isEqualTo(400);
  }

  /**
   * Codex review of PR #126 (P2): an offset cursor shifted when an entry was recorded between two
   * page requests, so page 2 repeated the last entry of page 1. The cursor names the last row read.
   */
  @Test
  @Tag("AC-S2-F17-008-01")
  void aNewerEntryRecordedBetweenTwoPagesNeitherRepeatsNorSkipsOne() throws Exception {
    Session finance = fx.staff(RoleCode.FINANCE_STAFF);
    String invoice = "INV-" + UUID.randomUUID();
    rows.writeMany("FINANCE", "CHARGE_ADJUSTED", "INVOICE", invoice, 15);
    List<UUID> before = rows.ids(Set.of("FINANCE"), "INVOICE", invoice);

    JsonNode first = data(search(finance, "FINANCE", "recordRef=" + invoice + "&size=10"));
    rows.write("FINANCE", "CHARGE_ADJUSTED", "INVOICE", invoice, Map.of(), null);
    JsonNode second =
        data(
            search(
                finance,
                "FINANCE",
                "recordRef=" + invoice + "&size=10&cursor=" + first.get("nextCursor").asText()));

    List<UUID> seen = new ArrayList<>();
    first.get("items").forEach(i -> seen.add(UUID.fromString(i.get("id").asText())));
    second.get("items").forEach(i -> seen.add(UUID.fromString(i.get("id").asText())));
    assertThat(seen).containsExactlyElementsOf(before);
    assertThat(second.get("nextCursor").isNull()).isTrue();
  }

  @Test
  @Tag("AC-S2-F17-008-02")
  void anEntryShowsItsContextAndItsCorrectionsBothWays() throws Exception {
    Session finance = fx.staff(RoleCode.FINANCE_STAFF);
    String invoice = "INV-" + UUID.randomUUID();
    UUID original =
        rows.write("FINANCE", "PAYMENT_CONFIRMED", "INVOICE", invoice, Map.of("paid", 400), null);
    UUID reversal =
        rows.write(
            "FINANCE",
            "PAYMENT_REVERSED",
            "INVOICE",
            invoice,
            Map.of("paid", 0),
            original,
            "Bank returned the transfer");

    JsonNode items = data(search(finance, "FINANCE", "recordRef=" + invoice)).get("items");

    JsonNode newest = items.get(0);
    JsonNode oldest = items.get(1);
    assertThat(newest.get("id").asText()).isEqualTo(reversal.toString());
    assertThat(newest.get("correctsId").asText()).isEqualTo(original.toString());
    assertThat(newest.get("actorRole").asText()).isEqualTo("SYNTHETIC_ROLE");
    assertThat(newest.get("effectiveAt").asText()).startsWith("2026-12-05T00:00");
    assertThat(newest.get("eventType").asText()).isEqualTo("PAYMENT_REVERSED");
    assertThat(newest.get("actorId").asText()).isNotBlank();
    assertThat(newest.get("recordedAt").asText()).isNotBlank();
    assertThat(newest.get("recordType").asText()).isEqualTo("INVOICE");
    assertThat(newest.get("recordRef").asText()).isEqualTo(invoice);
    assertThat(newest.get("reason").asText()).isEqualTo("Bank returned the transfer");
    assertThat(oldest.get("correctsId").isNull()).isTrue();
    assertThat(newest.get("changes").get("after").get("paid").asInt()).isZero();
    assertThat(newest.get("changes").get("before").get("before").asInt()).isEqualTo(1);
    assertThat(oldest.get("correctedBy").get(0).asText()).isEqualTo(reversal.toString());
  }

  @Test
  @Tag("AC-S2-F17-008-03")
  void financeStaffSeeFinancialEntriesOnlyAndOthersAreRefused() throws Exception {
    Session finance = fx.staff(RoleCode.FINANCE_STAFF);
    String ref = "REF-" + UUID.randomUUID();
    rows.write("FINANCE", "INVOICE_ISSUED", "INVOICE", ref, Map.of(), null);
    rows.write("RESIDENCY", "ROOM_ALLOCATED", "INVOICE", ref, Map.of(), null);
    rows.write("APPLICATION", "APPLICATION_APPROVED", "INVOICE", ref, Map.of(), null);
    new TransactionTemplate(transactions)
        .executeWithoutResult(status ->
            recorder.record(
                AuditEntry.byUser(
                    UUID.randomUUID(), "ACCOUNT_DEACTIVATED", "INVOICE", ref, Map.of(), Map.of())));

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
        data(search(finance, "FINANCE", "recordRef=" + ref))
            .get("items")
            .get(0)
            .get("changes")
            .get("after");

    assertThat(after.propertyNames()).containsExactly("paid");
  }

  private MockHttpServletResponse search(Session session, String domain, String query)
      throws Exception {
    return get(
        "/api/audit-history?domain=" + domain + (query.isEmpty() ? "" : "&" + query), session);
  }
}
