package vn.edu.hust.dmhust.modules.notification.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;
import vn.edu.hust.dmhust.modules.application.application.ApplicationAudit;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationOutcome;
import vn.edu.hust.dmhust.modules.application.domain.repository.write.ApplicationWriteRepository;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.notification.application.notice.ManageNoticeHandler;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.modules.notification.support.FeedPositionPin;
import vn.edu.hust.dmhust.platform.audit.AuditContext;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * 2.08's failure queues (AC-S2-F17-005-03) and accommodation audit history (AC-S2-F17-008-04)
 * behind the real scope checks of both accommodation processes: B's {@code
 * ApplicationAuditScopeAdapter}, under which every Accommodation Staff member sees every 2.04 entry
 * of an existing record (OPEN-11 decided "all" by record 34, {@code
 * backend/docs/reviews/sprint2/34-approval-record-s2-f17.md}; F13-BA-01), and D's {@code
 * ResidencyAuditScopeAdapter}, under which a 2.05 entry is in scope when its room is in one of the
 * member's buildings. The RESIDENCY notices and entries come from D's real allocation; the 2.04
 * notice from B's real feed over B's outcome writer, and its entry from B's audit builder.
 */
class RealScopeAccessIT extends ResidencyIT {

  private static final String FAILURES = "/api/notice-failures";
  private static final String HISTORY = "/api/audit-history?domain=";

  @Autowired private ManageNoticeHandler notices;
  @Autowired private ApplicationWriteRepository applications;
  @Autowired private AuditRecorder recorder;

  private UUID elsewhere;
  private UUID far;

  @BeforeEach
  void anotherBuilding() {
    elsewhere = fixtures.housing().building(10);
    far = fixtures.housing().room(elsewhere, "3", fixtures.housing().roomType(2, SINCE), SINCE);
    inScope(staff, elsewhere);
  }

  /** What one test writes: two allocations in two buildings and one decided application. */
  private record World(UUID mine, UUID theirs, UUID application, UUID financeInvoice) {}

  private World world() {
    UUID mine = allocated(room);
    UUID theirs = allocated(far);
    Applied applied = apply(studying(), 0, FEB_1, JUN_30);
    try (FeedPositionPin residency =
            FeedPositionPin.at(jdbc, NoticeSource.RESIDENCY, outcomeHead() - 2);
        FeedPositionPin application =
            FeedPositionPin.at(jdbc, NoticeSource.APPLICATION, applicationHead())) {
      new TransactionTemplate(transactions)
          .executeWithoutResult(status ->
              applications.createOutcomes(
                  List.of(
                      new ApplicationOutcome(
                          UUID.randomUUID(),
                          ApplicationOutcome.Kind.APPLICATION_APPROVED,
                          applied.student(),
                          applied.id(),
                          NOW))));
      notices.poll(NoticeSource.RESIDENCY, 10);
      notices.poll(NoticeSource.APPLICATION, 10);
      assertThat(residency.position()).isEqualTo(outcomeHead());
      assertThat(application.position()).isEqualTo(applicationHead());
    }
    new TransactionTemplate(transactions)
        .executeWithoutResult(status ->
            recorder.record(
                ApplicationAudit.byStaff(
                    staff,
                    "APPLICATION_APPROVED",
                    ApplicationAudit.TARGET_APPLICATION,
                    applied.id(),
                    Map.of("status", "UNDER_REVIEW"),
                    Map.of("status", "APPROVED"))));
    UUID invoice = UUID.randomUUID();
    financeNotice(studentOf(mine), invoice);
    for (String ref : List.of(mine.toString(), theirs.toString(), applied.id().toString())) {
      failForGood(ref);
    }
    failForGood(invoice.toString());
    return new World(mine, theirs, applied.id(), invoice);
  }

  @Test
  @Tag("AC-S2-F17-005-03")
  void eachTeamSeesAndRetriesOnlyTheEntriesItsScopeChecksAccept() throws Exception {
    World w = world();
    Session ofBuilding = member(building);
    Session ofElsewhere = member(elsewhere);
    Session ofNeither = member(fixtures.housing().building(5));
    Session finance = students.staff(RoleCode.FINANCE_STAFF);

    // B's check: every member sees the 2.04 entry; D's: only the building of the room
    assertThat(queue(ofBuilding, "ACCOMMODATION"))
        .contains(delivery(w.application()), delivery(w.mine()))
        .doesNotContain(delivery(w.theirs()), delivery(w.financeInvoice()));
    assertThat(queue(ofElsewhere, "ACCOMMODATION"))
        .contains(delivery(w.application()), delivery(w.theirs()))
        .doesNotContain(delivery(w.mine()));
    assertThat(queue(ofNeither, "ACCOMMODATION"))
        .contains(delivery(w.application()))
        .doesNotContain(delivery(w.mine()), delivery(w.theirs()));
    // every Active Finance Staff member sees the financial entry, and no accommodation one
    assertThat(queue(finance, "FINANCE"))
        .contains(delivery(w.financeInvoice()))
        .doesNotContain(delivery(w.mine()), delivery(w.application()));
    assertThat(status(HttpMethod.GET, FAILURES + "?team=ACCOMMODATION", finance)).isEqualTo(403);
    assertThat(status(HttpMethod.GET, FAILURES + "?team=FINANCE", ofBuilding)).isEqualTo(403);
    Session manager = students.staff(RoleCode.HOUSING_MANAGER);
    assertThat(status(HttpMethod.GET, FAILURES + "?team=ACCOMMODATION", manager)).isEqualTo(403);
    assertThat(status(HttpMethod.GET, FAILURES + "?team=FINANCE", manager)).isEqualTo(403);

    // an out-of-scope entry is answered like a missing one, and is not retried
    Response hidden = retry(ofBuilding, delivery(w.theirs()));
    Response missing = retry(ofBuilding, UUID.randomUUID());
    assertThat(hidden.status()).isEqualTo(404);
    assertThat(hidden.body()).isEqualTo(missing.body());
    assertThat(deliveryStatus(w.theirs())).isEqualTo("FAILED");
    assertThat(retry(ofBuilding, delivery(w.financeInvoice())).status()).isEqualTo(404);
    assertThat(retry(finance, delivery(w.mine())).status()).isEqualTo(404);

    // in scope: retried
    assertThat(retry(ofNeither, delivery(w.application())).status()).isEqualTo(200);
    assertThat(retry(ofElsewhere, delivery(w.theirs())).status()).isEqualTo(200);
    assertThat(retry(finance, delivery(w.financeInvoice())).status()).isEqualTo(200);
    assertThat(deliveryStatus(w.theirs())).isEqualTo("PENDING");
  }

  @Test
  @Tag("AC-S2-F17-008-04")
  void accommodationHistoryShowsEntriesTheirProcessAcceptsAndNoFinancialOne() throws Exception {
    World w = world();
    Session ofBuilding = member(building);
    Session ofNeither = member(fixtures.housing().building(5));
    String application = "&recordType=APPLICATION&recordRef=" + w.application();
    financeEntry(w.application());

    // B's rule: every member sees the 2.04 entry, whatever the building
    for (Session member : List.of(ofBuilding, ofNeither)) {
      JsonNode page = history(member, "ACCOMMODATION" + application);
      assertThat(page.get("items")).hasSize(1);
      assertThat(page.get("items").get(0).get("domain").asText()).isEqualTo("APPLICATION");
      assertThat(page.get("items").get(0).get("eventType").asText())
          .isEqualTo("APPLICATION_APPROVED");
    }
    // D's rule: the building of the room
    assertThat(refs(history(ofBuilding, "ACCOMMODATION" + ofAssignment(w.mine()))))
        .containsExactly(w.mine().toString());
    JsonNode hidden = history(ofBuilding, "ACCOMMODATION" + ofAssignment(w.theirs()));
    assertThat(hidden.get("items")).isEmpty();
    assertThat(hidden)
        .as("an out-of-scope record is answered like a missing one")
        .isEqualTo(history(ofBuilding, "ACCOMMODATION" + ofAssignment(UUID.randomUUID())));
    assertThat(refs(history(ofNeither, "ACCOMMODATION" + ofAssignment(w.mine())))).isEmpty();
    // no financial entry in the accommodation history, even on the same record
    JsonNode byActor = history(ofBuilding, "ACCOMMODATION&actorId=" + staff);
    assertThat(byActor.get("items").valueStream().map(i -> i.get("domain").asText()))
        .doesNotContain("FINANCE")
        .contains("APPLICATION", "RESIDENCY");
    assertThat(history(ofBuilding, "ACCOMMODATION" + application).get("items")).hasSize(1);
    assertThat(status(HttpMethod.GET, HISTORY + "FINANCE", ofBuilding)).isEqualTo(403);
  }

  private Session member(UUID... buildings) {
    Session member = students.staff(RoleCode.ACCOMMODATION_STAFF);
    inScope(member.accountId(), buildings);
    return member;
  }

  private long outcomeHead() {
    return jdbc.queryForObject(
        "SELECT coalesce(max(sequence), 0) FROM assignment_outcome", Long.class);
  }

  private long applicationHead() {
    return jdbc.queryForObject(
        "SELECT coalesce(max(position), 0) FROM application_outcome", Long.class);
  }

  /** A FINANCE notice of an issued invoice, as the poller stores one. */
  private void financeNotice(UUID student, UUID invoice) {
    jdbc.update(
        "INSERT INTO notice (id, recipient_account_id, source, source_event_id, kind, record_type,"
            + " record_ref, owning_team, outcome_recorded_at, created_at)"
            + " VALUES (?, ?, 'FINANCE', ?, 'INVOICE_ISSUED', 'INVOICE', ?, 'FINANCE', ?, ?)",
        UUID.randomUUID(),
        student,
        "scope-" + invoice,
        invoice.toString(),
        Timestamp.from(NOW),
        Timestamp.from(NOW));
    jdbc.update(
        "INSERT INTO notice_delivery (id, notice_id, channel, status, attempts, next_attempt_at,"
            + " updated_at, version)"
            + " SELECT ?, id, 'EMAIL', 'PENDING', 0, ?, ?, 0 FROM notice WHERE source_event_id = ?",
        UUID.randomUUID(),
        Timestamp.from(NOW),
        Timestamp.from(NOW),
        "scope-" + invoice);
  }

  /** A FINANCE audit entry on the 2.04 record's reference: never part of the accommodation view. */
  private void financeEntry(UUID record) {
    new TransactionTemplate(transactions)
        .executeWithoutResult(status ->
            recorder.record(
                AuditEntry.byUser(
                        staff, "CHARGE_ADJUSTED", "APPLICATION", record.toString(), null, Map.of())
                    .withContext(new AuditContext("FINANCE", "FINANCE_STAFF", null, null))));
  }

  /** The delivery of the notice linked to {@code recordRef} fails for good. */
  private void failForGood(String recordRef) {
    int updated =
        jdbc.update(
            "UPDATE notice_delivery SET status = 'FAILED', attempts = 3, next_attempt_at = NULL,"
                + " last_error_class = 'CONNECT', updated_at = ?"
                + " WHERE notice_id IN (SELECT id FROM notice WHERE record_ref = ?)",
            Timestamp.from(NOW),
            recordRef);
    assertThat(updated).as("one delivery of %s", recordRef).isEqualTo(1);
  }

  private UUID delivery(UUID recordRef) {
    return jdbc.queryForObject(
        "SELECT d.id FROM notice_delivery d JOIN notice n ON n.id = d.notice_id"
            + " WHERE n.record_ref = ?",
        UUID.class,
        recordRef.toString());
  }

  private String deliveryStatus(UUID recordRef) {
    return jdbc.queryForObject(
        "SELECT d.status FROM notice_delivery d JOIN notice n ON n.id = d.notice_id"
            + " WHERE n.record_ref = ?",
        String.class,
        recordRef.toString());
  }

  private List<UUID> queue(Session session, String team) throws Exception {
    List<UUID> ids = new ArrayList<>();
    int page = 0;
    JsonNode body;
    do {
      Response r =
          call(
              HttpMethod.GET, FAILURES + "?team=" + team + "&size=100&page=" + page, session, null);
      assertThat(r.status()).as("%s", r.body()).isEqualTo(200);
      body = r.data();
      body.get("items").forEach(item -> ids.add(UUID.fromString(item.get("id").asText())));
      page++;
    } while (page < body.get("totalPages").asInt());
    return ids;
  }

  private Response retry(Session session, UUID delivery) throws Exception {
    return call(HttpMethod.POST, FAILURES + "/" + delivery + "/retry", session, null);
  }

  private int status(HttpMethod method, String url, Session session) throws Exception {
    return call(method, url, session, null).status();
  }

  private JsonNode history(Session member, String filter) throws Exception {
    Response response = call(HttpMethod.GET, HISTORY + filter, member, null);
    assertThat(response.status()).as("%s", response.body()).isEqualTo(200);
    return response.data();
  }

  private static String ofAssignment(UUID assignment) {
    return "&recordType=ROOM_ASSIGNMENT&recordRef=" + assignment;
  }

  private static List<String> refs(JsonNode page) {
    return page.get("items").valueStream().map(i -> i.get("recordRef").asText()).toList();
  }
}
