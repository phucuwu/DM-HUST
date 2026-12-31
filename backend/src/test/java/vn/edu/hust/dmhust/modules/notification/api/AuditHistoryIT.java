package vn.edu.hust.dmhust.modules.notification.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Instant;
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
import vn.edu.hust.dmhust.modules.notification.support.NotificationTestConfig;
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
  @Tag("AC-S2-F15-010-04")
  @Tag("BR-S2-NOT-02")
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
  @Tag("AC-S2-F15-010-04")
  @Tag("BR-S2-NOT-02")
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

  @Test
  @Tag("AC-S2-F17-008-06")
  void anOutcomeWithoutItsDeclaredEntryIsMarkedAsAGapUntilTheEntryExists() throws Exception {
    Session staff = fx.staff(RoleCode.ACCOMMODATION_STAFF);
    String ref = UUID.randomUUID().toString();
    notice(fx.approved("gap-approved"), "APPLICATION", "APPLICATION_APPROVED", "APPLICATION", ref);
    inApplicationScope(staff, "APPLICATION", ref);

    JsonNode before = data(searchRecord(staff, "APPLICATION", ref, ""));
    rows.write("APPLICATION", "APPLICATION_APPROVED", "APPLICATION", ref, Map.of(), null);
    JsonNode after = data(searchRecord(staff, "APPLICATION", ref, ""));

    assertThat(before.get("items")).isEmpty();
    assertThat(before.get("gaps")).hasSize(1);
    JsonNode gap = before.get("gaps").get(0);
    assertThat(gap.get("domain").asText()).isEqualTo("APPLICATION");
    assertThat(gap.get("outcomeKind").asText()).isEqualTo("APPLICATION_APPROVED");
    assertThat(gap.get("expectedEventTypes"))
        .extracting(JsonNode::asText)
        .containsExactly("APPLICATION_APPROVED");
    assertThat(gap.get("recordType").asText()).isEqualTo("APPLICATION");
    assertThat(gap.get("recordRef").asText()).isEqualTo(ref);
    assertThat(gap.get("outcomeRecordedAt").asText()).startsWith("2026-12-01T03:00");
    // the entry exists in the reviewed domain; whether this caller may read it is 008-04's check
    assertThat(after.get("gaps")).isEmpty();
  }

  @Test
  @Tag("AC-S2-F17-008-06")
  void anAppealDecisionIsDocumentedByEitherDeclaredType() throws Exception {
    Session staff = fx.staff(RoleCode.ACCOMMODATION_STAFF);
    Session student = fx.approved("gap-appeal");
    String dismissed = UUID.randomUUID().toString();
    String undecided = UUID.randomUUID().toString();
    notice(student, "APPLICATION", "APPEAL_DECIDED", "APPEAL", dismissed);
    notice(student, "APPLICATION", "APPEAL_DECIDED", "APPEAL", undecided);
    inApplicationScope(staff, "APPEAL", dismissed);
    inApplicationScope(staff, "APPEAL", undecided);
    rows.write("APPLICATION", "APPEAL_DISMISSED", "APPEAL", dismissed, Map.of(), null);

    JsonNode covered = data(searchRecord(staff, "APPEAL", dismissed, ""));
    JsonNode missing = data(searchRecord(staff, "APPEAL", undecided, ""));

    assertThat(covered.get("gaps")).isEmpty();
    assertThat(missing.get("gaps")).hasSize(1);
    assertThat(missing.get("gaps").get(0).get("expectedEventTypes"))
        .extracting(JsonNode::asText)
        .containsExactly("APPEAL_DISMISSED", "APPEAL_UPHELD");
  }

  /**
   * An entry without the review's domain (as every 2.04 row on {@code main} at c81aafdf is written,
   * audit-event catalog §5) is not part of the history the reviewer sees, so the gap stays.
   */
  @Test
  @Tag("AC-S2-F17-008-06")
  void anEntryOutsideTheReviewedDomainDoesNotCloseTheGap() throws Exception {
    Session staff = fx.staff(RoleCode.ACCOMMODATION_STAFF);
    String ref = UUID.randomUUID().toString();
    notice(fx.approved("gap-nodomain"), "APPLICATION", "APPLICATION_REJECTED", "APPLICATION", ref);
    inApplicationScope(staff, "APPLICATION", ref);
    new TransactionTemplate(transactions)
        .executeWithoutResult(status ->
            recorder.record(
                AuditEntry.byUser(
                    UUID.randomUUID(),
                    "APPLICATION_REJECTED",
                    "APPLICATION",
                    ref,
                    Map.of(),
                    Map.of())));

    JsonNode page = data(searchRecord(staff, "APPLICATION", ref, ""));

    assertThat(page.get("gaps"))
        .extracting(g -> g.get("outcomeKind").asText())
        .containsExactly("APPLICATION_REJECTED");
  }

  @Test
  @Tag("AC-S2-F17-008-06")
  void aRecordOutOfTheCallersScopeShowsNoGap() throws Exception {
    Session staff = fx.staff(RoleCode.ACCOMMODATION_STAFF);
    String ref = UUID.randomUUID().toString();
    notice(fx.approved("gap-scope"), "APPLICATION", "APPLICATION_APPROVED", "APPLICATION", ref);

    JsonNode page = data(searchRecord(staff, "APPLICATION", ref, ""));

    assertThat(page.get("items")).isEmpty();
    assertThat(page.get("gaps")).isEmpty();
  }

  @Test
  @Tag("AC-S2-F17-008-06")
  void onlyASearchForOneRecordAndAMatchingEventTypeShowsGaps() throws Exception {
    Session staff = fx.staff(RoleCode.ACCOMMODATION_STAFF);
    String ref = UUID.randomUUID().toString();
    notice(fx.approved("gap-filter"), "APPLICATION", "APPLICATION_APPROVED", "APPLICATION", ref);
    inApplicationScope(staff, "APPLICATION", ref);

    JsonNode byRefOnly = data(search(staff, "ACCOMMODATION", "recordRef=" + ref));
    JsonNode otherType =
        data(searchRecord(staff, "APPLICATION", ref, "&eventType=APPLICATION_SUBMITTED"));
    JsonNode sameType =
        data(searchRecord(staff, "APPLICATION", ref, "&eventType=APPLICATION_APPROVED"));

    assertThat(byRefOnly.get("gaps")).isEmpty();
    assertThat(otherType.get("gaps")).isEmpty();
    assertThat(sameType.get("gaps")).hasSize(1);
  }

  /**
   * A kind outside the producers' (here a reminder kind on a RESIDENCY notice) has no declared
   * event type (audit-event catalog §3, §4), so P-08 has nothing to compare and marks no gap for
   * it.
   */
  @Test
  @Tag("AC-S2-F17-008-06")
  void outcomesWithoutADeclaredEventTypeMarkNoGap() throws Exception {
    Session staff = fx.staff(RoleCode.ACCOMMODATION_STAFF);
    Session finance = fx.staff(RoleCode.FINANCE_STAFF);
    Session student = fx.approved("gap-undeclared");
    String assignment = UUID.randomUUID().toString();
    String invoice = UUID.randomUUID().toString();
    notice(student, "RESIDENCY", "REMINDER_BEFORE_DUE", "ASSIGNMENT", assignment);
    notice(student, "FINANCE", "REMINDER_BEFORE_DUE", "INVOICE", invoice);
    NotificationTestConfig.RESIDENCY_RECORDS_IN_SCOPE.add(
        staff.accountId() + ":ASSIGNMENT:" + assignment);

    JsonNode residency =
        data(search(staff, "ACCOMMODATION", "recordType=ASSIGNMENT&recordRef=" + assignment));
    JsonNode financial =
        data(search(finance, "FINANCE", "recordType=INVOICE&recordRef=" + invoice));

    assertThat(residency.get("gaps")).isEmpty();
    assertThat(financial.get("gaps")).isEmpty();
  }

  /**
   * C's 2.06 outcomes are declared with C's emission (S2-F15 finance audit catalog, record 29
   * AU-7): an issued invoice or a posted adjustment without its FINANCE entry is a gap until the
   * entry exists.
   */
  @Test
  @Tag("AC-S2-F17-008-06")
  @Tag("AC-S2-F15-010-01")
  @Tag("AC-S2-F15-010-04")
  @Tag("BR-S2-NOT-02")
  void financeIssueAndAdjustmentOutcomesAreGapsUntilTheirEntryExists() throws Exception {
    Session finance = fx.staff(RoleCode.FINANCE_STAFF);
    Session student = fx.approved("gap-finance");
    String invoice = UUID.randomUUID().toString();
    String adjustment = UUID.randomUUID().toString();
    notice(student, "FINANCE", "INVOICE_ISSUED", "INVOICE", invoice);
    notice(student, "FINANCE", "CHARGE_ADJUSTED", "ADJUSTMENT", adjustment);

    JsonNode issued = data(search(finance, "FINANCE", "recordType=INVOICE&recordRef=" + invoice));
    JsonNode adjusted =
        data(search(finance, "FINANCE", "recordType=ADJUSTMENT&recordRef=" + adjustment));

    assertThat(issued.get("gaps")).hasSize(1);
    assertThat(issued.get("gaps").get(0).get("expectedEventTypes"))
        .extracting(JsonNode::asText)
        .containsExactly("INVOICE_ISSUED");
    assertThat(adjusted.get("gaps")).hasSize(1);
    assertThat(adjusted.get("gaps").get(0).get("expectedEventTypes"))
        .extracting(JsonNode::asText)
        .containsExactly("CHARGE_ADJUSTED");

    rows.write("FINANCE", "INVOICE_ISSUED", "INVOICE", invoice, Map.of(), null);
    rows.write("FINANCE", "CHARGE_ADJUSTED", "ADJUSTMENT", adjustment, Map.of(), null);

    assertThat(
            data(search(finance, "FINANCE", "recordType=INVOICE&recordRef=" + invoice)).get("gaps"))
        .isEmpty();
    assertThat(
            data(search(finance, "FINANCE", "recordType=ADJUSTMENT&recordRef=" + adjustment))
                .get("gaps"))
        .isEmpty();
  }

  /** A rejected claim without its FINANCE entry is a gap until the entry exists. */
  @Test
  @Tag("AC-S2-F17-008-06")
  void aRejectedClaimIsAGapUntilItsEntryExists() throws Exception {
    Session finance = fx.staff(RoleCode.FINANCE_STAFF);
    Session student = fx.approved("gap-claim");
    String claim = UUID.randomUUID().toString();
    String query = "recordType=PAYMENT_CLAIM&recordRef=" + claim;
    notice(student, "FINANCE", "PAYMENT_CLAIM_REJECTED", "PAYMENT_CLAIM", claim);

    JsonNode missing = data(search(finance, "FINANCE", query));
    assertThat(missing.get("gaps")).hasSize(1);
    assertThat(missing.get("gaps").get(0).get("expectedEventTypes"))
        .extracting(JsonNode::asText)
        .containsExactly("PAYMENT_CLAIM_REJECTED");

    rows.write("FINANCE", "PAYMENT_CLAIM_REJECTED", "PAYMENT_CLAIM", claim, Map.of(), null);
    assertThat(data(search(finance, "FINANCE", query)).get("gaps")).isEmpty();
  }

  /**
   * C's receipt posting declares its two 2.07 outcomes (record 29 P-5/AU-8): a confirmed or
   * corrected posting without its FINANCE entry on the same F16 action is a gap until it exists.
   */
  @Test
  @Tag("AC-S2-F17-008-06")
  @Tag("AC-S2-F15-010-01")
  void paymentPostingOutcomesAreGapsUntilTheirEntryExists() throws Exception {
    Session finance = fx.staff(RoleCode.FINANCE_STAFF);
    Session student = fx.approved("gap-payment");
    String confirmed = UUID.randomUUID().toString();
    String corrected = UUID.randomUUID().toString();
    notice(student, "FINANCE", "PAYMENT_CLAIM_CONFIRMED", "PAYMENT_ACTION", confirmed);
    notice(student, "FINANCE", "PAYMENT_POSTING_CORRECTED", "PAYMENT_ACTION", corrected);

    assertThat(
            data(search(finance, "FINANCE", "recordType=PAYMENT_ACTION&recordRef=" + confirmed))
                .get("gaps")
                .get(0)
                .get("expectedEventTypes"))
        .extracting(JsonNode::asText)
        .containsExactly("PAYMENT_POSTED");
    assertThat(
            data(search(finance, "FINANCE", "recordType=PAYMENT_ACTION&recordRef=" + corrected))
                .get("gaps")
                .get(0)
                .get("expectedEventTypes"))
        .extracting(JsonNode::asText)
        .containsExactly("PAYMENT_POSTING_CORRECTED");

    rows.write("FINANCE", "PAYMENT_POSTED", "PAYMENT_ACTION", confirmed, Map.of(), null);
    rows.write("FINANCE", "PAYMENT_POSTING_CORRECTED", "PAYMENT_ACTION", corrected, Map.of(), null);

    assertThat(
            data(search(finance, "FINANCE", "recordType=PAYMENT_ACTION&recordRef=" + confirmed))
                .get("gaps"))
        .isEmpty();
    assertThat(
            data(search(finance, "FINANCE", "recordType=PAYMENT_ACTION&recordRef=" + corrected))
                .get("gaps"))
        .isEmpty();
  }

  private MockHttpServletResponse searchRecord(
      Session session, String recordType, String recordRef, String more) throws Exception {
    return search(
        session, "ACCOMMODATION", "recordType=" + recordType + "&recordRef=" + recordRef + more);
  }

  /** A notice of one producer outcome, as the feed poller stores it. */
  private void notice(
      Session student, String source, String kind, String recordType, String recordRef) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO notice (id, recipient_account_id, source, source_event_id, kind, record_type,"
            + " record_ref, owning_team, outcome_recorded_at, created_at)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
        id,
        student.accountId(),
        source,
        "gap-" + id,
        kind,
        recordType,
        recordRef,
        "FINANCE".equals(source) ? "FINANCE" : "ACCOMMODATION",
        Timestamp.from(Instant.parse("2026-12-01T03:00:00Z")),
        Timestamp.from(Instant.now()));
  }

  private static void inApplicationScope(Session staff, String recordType, String recordRef) {
    NotificationTestConfig.APPLICATION_RECORDS_IN_SCOPE.add(
        staff.accountId() + ":" + recordType + ":" + recordRef);
  }

  private MockHttpServletResponse search(Session session, String domain, String query)
      throws Exception {
    return get(
        "/api/audit-history?domain=" + domain + (query.isEmpty() ? "" : "&" + query), session);
  }
}
