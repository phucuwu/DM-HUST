package vn.edu.hust.dmhust.modules.notification.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.notification.support.NotificationIT;
import vn.edu.hust.dmhust.modules.notification.support.NotificationTestConfig;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * S2-F17 T122 (http-api §4): each team sees and retries only its own queue, Accommodation Staff
 * only within the scope check of the notice's source, and no response carries an email address. B's
 * APPLICATION scope check has no double (OPEN-11): its half is NOT RUN beyond "no check, no entry".
 */
class NoticeFailureApiIT extends NotificationIT {

  @Test
  @Tag("AC-S2-F17-005-03")
  void financeStaffListAndRetryOnlyFinanceEntries() throws Exception {
    Session student = fx.approved("nfq-fin");
    UUID invoice =
        failed(student, "FINANCE", "REMINDER", "REMINDER_BEFORE_DUE", "INVOICE", "INV-NFQ");
    UUID residency =
        failed(student, "ACCOMMODATION", "RESIDENCY", "ROOM_ALLOCATED", "ASSIGNMENT", "ASG-NFQ-F");
    Session finance = fx.staff(RoleCode.FINANCE_STAFF);

    assertThat(ids("FINANCE", finance)).contains(invoice).doesNotContain(residency);
    assertThat(get("/api/notice-failures?team=ACCOMMODATION", finance).getStatus()).isEqualTo(403);
    assertThat(retry(residency, finance).getStatus()).isEqualTo(404);
    MockHttpServletResponse retried = retry(invoice, finance);
    assertThat(retried.getStatus()).isEqualTo(200);
    assertThat(data(retried).get("status").asText()).isEqualTo("PENDING");
    assertThat(status(residency)).isEqualTo("FAILED");
  }

  @Test
  @Tag("AC-S2-F17-005-03")
  void accommodationStaffSeeAnEntryOnlyWhenTheScopeCheckAcceptsIt() throws Exception {
    Session student = fx.approved("nfq-acc");
    String ref = "ASG-" + UUID.randomUUID();
    UUID entry = failed(student, "ACCOMMODATION", "RESIDENCY", "ROOM_ALLOCATED", "ASSIGNMENT", ref);
    UUID application =
        failed(
            student,
            "ACCOMMODATION",
            "APPLICATION",
            "APPLICATION_APPROVED",
            "APPLICATION",
            "APP-" + UUID.randomUUID());
    UUID invoice =
        failed(student, "FINANCE", "REMINDER", "REMINDER_BEFORE_DUE", "INVOICE", "INV-NFQ-A");
    Session staff = fx.staff(RoleCode.ACCOMMODATION_STAFF);

    assertThat(ids("ACCOMMODATION", staff)).doesNotContain(entry, application, invoice);
    assertThat(retry(entry, staff).getStatus()).isEqualTo(404);
    assertThat(get("/api/notice-failures?team=FINANCE", staff).getStatus()).isEqualTo(403);

    NotificationTestConfig.RESIDENCY_RECORDS_IN_SCOPE.add(staff.accountId() + ":ASSIGNMENT:" + ref);

    JsonNode page = data(get("/api/notice-failures?team=ACCOMMODATION&size=100", staff));
    assertThat(ids("ACCOMMODATION", staff)).contains(entry).doesNotContain(application, invoice);
    assertThat(page.get("totalElements").asLong()).isEqualTo(page.get("items").size());
    assertThat(retry(application, staff).getStatus()).isEqualTo(404);
    assertThat(retry(invoice, staff).getStatus()).isEqualTo(404);
    assertThat(data(retry(entry, staff)).get("status").asText()).isEqualTo("PENDING");
  }

  @Test
  @Tag("AC-S2-F17-005-03")
  void noResponseCarriesAnEmailAddress() throws Exception {
    Session student = fx.approved("nfq-mail");
    String address = emailOf(student.accountId());
    UUID invoice =
        failed(student, "FINANCE", "REMINDER", "REMINDER_BEFORE_DUE", "INVOICE", "INV-NFQ-M");
    Session finance = fx.staff(RoleCode.FINANCE_STAFF);

    String list = get("/api/notice-failures?team=FINANCE&size=100", finance).getContentAsString();
    String retried = retry(invoice, finance).getContentAsString();

    assertThat(list).contains(invoice.toString()).doesNotContain(address).doesNotContain("@");
    assertThat(retried).doesNotContain(address).doesNotContain("@");
  }

  @Test
  @Tag("AC-S2-F17-005-03")
  void studentsAndUnknownTeamsAreRefused() throws Exception {
    Session student = fx.approved("nfq-refuse");
    UUID invoice =
        failed(student, "FINANCE", "REMINDER", "REMINDER_BEFORE_DUE", "INVOICE", "INV-NFQ-R");
    Session finance = fx.staff(RoleCode.FINANCE_STAFF);

    assertThat(get("/api/notice-failures?team=FINANCE", student).getStatus()).isEqualTo(403);
    assertThat(retry(invoice, student).getStatus()).isEqualTo(403);
    MockHttpServletResponse unknown = get("/api/notice-failures?team=HOUSING", finance);
    assertThat(unknown.getStatus()).isEqualTo(400);
    assertThat(code(unknown)).isEqualTo("VALIDATION_FAILED");
    assertThat(get("/api/notice-failures", finance).getStatus()).isEqualTo(400);
    assertThat(retry(UUID.randomUUID(), finance).getStatus()).isEqualTo(404);
  }

  private MockHttpServletResponse retry(UUID deliveryId, Session staff) throws Exception {
    return post("/api/notice-failures/" + deliveryId + "/retry", staff, null);
  }

  private List<UUID> ids(String team, Session staff) throws Exception {
    List<UUID> ids = new ArrayList<>();
    int page = 0;
    JsonNode body;
    do {
      body = data(get("/api/notice-failures?team=" + team + "&size=100&page=" + page, staff));
      body.get("items").forEach(item -> ids.add(UUID.fromString(item.get("id").asText())));
      page++;
    } while (page < body.get("totalPages").asInt());
    return ids;
  }

  private String status(UUID deliveryId) {
    return jdbc.queryForObject(
        "SELECT status FROM notice_delivery WHERE id = ?", String.class, deliveryId);
  }

  /** A notice with an exhausted delivery; returns the delivery id. */
  private UUID failed(
      Session student, String team, String source, String kind, String recordType, String ref) {
    UUID notice = UUID.randomUUID();
    UUID delivery = UUID.randomUUID();
    Instant now = Instant.now();
    jdbc.update(
        "INSERT INTO notice (id, recipient_account_id, source, source_event_id, kind, record_type,"
            + " record_ref, owning_team, outcome_recorded_at, created_at)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
        notice,
        student.accountId(),
        source,
        "nfq-" + notice,
        kind,
        recordType,
        ref,
        team,
        java.sql.Timestamp.from(now),
        java.sql.Timestamp.from(now));
    jdbc.update(
        "INSERT INTO notice_delivery (id, notice_id, channel, status, attempts, next_attempt_at,"
            + " last_error_class, updated_at, version)"
            + " VALUES (?, ?, 'EMAIL', 'FAILED', 3, NULL, 'CONNECT', ?, 0)",
        delivery,
        notice,
        java.sql.Timestamp.from(now));
    return delivery;
  }
}
