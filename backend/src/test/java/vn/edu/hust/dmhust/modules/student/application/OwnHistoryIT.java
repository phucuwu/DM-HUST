package vn.edu.hust.dmhust.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.edu.hust.dmhust.modules.student.application.CorrectionRequestIT.OWN;
import static vn.edu.hust.dmhust.modules.student.application.CorrectionRequestIT.QUEUE;
import static vn.edu.hust.dmhust.modules.student.application.CorrectionRequestIT.changes;
import static vn.edu.hust.dmhust.modules.student.application.CorrectionRequestIT.request;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;
import vn.edu.hust.dmhust.modules.student.StudentFixtures;
import vn.edu.hust.dmhust.support.TestSessions;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * S1-F03 T050, T051 (and S1-F02 T097, the audit shape they read): a student's own profile history
 * (US-S1-F03-009).
 */
class OwnHistoryIT extends StudentApiIT {

  static final String HISTORY = "/api/me/student-profile/history";

  /**
   * The history is ordered by event time. The system clock can return the same instant for two
   * quick steps (about 1 ms or coarser on Windows), and the audit id that breaks the tie is random,
   * so this test gives each audited step its own instant.
   */
  @TestConfiguration(proxyBeanMethods = false)
  static class IncreasingClockConfig {

    @Bean
    @Primary
    Clock increasingClock() {
      return new IncreasingClock();
    }
  }

  /** The system clock, but never the same or an earlier instant twice. */
  static final class IncreasingClock extends Clock {

    private Instant last = Instant.EPOCH;

    @Override
    public synchronized Instant instant() {
      Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
      last = now.isAfter(last) ? now : last.plus(1, ChronoUnit.MILLIS);
      return last;
    }

    @Override
    public ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      throw new UnsupportedOperationException("Always UTC");
    }
  }

  private static List<String> events(JsonNode page) {
    List<String> events = new ArrayList<>();
    page.get("items").forEach(item -> events.add(item.get("event").asText()));
    return events;
  }

  /** Submit, reject, resubmit, approve, correct, update the phone, request, decide. */
  private Session everything(String prefix) throws Exception {
    Map<String, Object> profile = StudentFixtures.profile("Student " + prefix);
    Session student = fx.pending(prefix, profile);
    fx.review(student.accountId(), "reject", "Photo missing");
    profile.put("fullName", "Student " + prefix + " again");
    assertThat(put("/api/me/student-profile", student, profile).getStatus()).isEqualTo(200);
    fx.review(student.accountId(), "approve", null);
    Map<String, Object> correction = new LinkedHashMap<>();
    correction.put("version", fx.version(student.accountId()));
    correction.put("faculty", "School of Chemistry");
    assertThat(
            patch("/api/students/" + student.accountId(), fx.administrator(), correction)
                .getStatus())
        .isEqualTo(200);
    profile.put("faculty", "School of Chemistry");
    profile.put("phone", "0987654321");
    assertThat(put("/api/me/student-profile", student, profile).getStatus()).isEqualTo(200);
    MockHttpServletResponse asked =
        post(OWN, student, request(changes("academicProgram", "Data Science"), "Moved program"));
    String id = data(asked).get("requestId").asText();
    assertThat(post(QUEUE + "/" + id + "/approve", fx.administrator(), null).getStatus())
        .isEqualTo(200);
    return student;
  }

  @Test
  @Tag("AC-S1-F03-009-01")
  void theHistoryListsEveryProfileEventNewestFirstWithFieldsValuesAndRoles() throws Exception {
    Session student = everything("history");

    JsonNode page = data(get(HISTORY + "?size=50", student));

    // the approval of a request and the correction it applies share one transaction: either order
    assertThat(events(page).subList(0, 2))
        .containsExactlyInAnyOrder("PROFILE_CORRECTED", "CORRECTION_REQUEST_APPROVED");
    assertThat(events(page).subList(2, events(page).size()))
        .containsExactly(
            "CORRECTION_REQUESTED",
            "PROFILE_PHONE_UPDATED",
            "PROFILE_CORRECTED",
            "PROFILE_APPROVED",
            "PROFILE_SUBMITTED",
            "PROFILE_REJECTED",
            "PROFILE_SUBMITTED");
    JsonNode items = page.get("items");
    JsonNode rejected = items.get(7);
    assertThat(rejected.get("actorRole").asText()).isEqualTo("HOUSING_MANAGER");
    assertThat(rejected.get("reason").asText()).isEqualTo("Photo missing");
    JsonNode corrected = items.get(4);
    assertThat(corrected.get("actorRole").asText()).isEqualTo("SYSTEM_ADMINISTRATOR");
    assertThat(corrected.get("changes").toString())
        .contains("\"field\":\"faculty\"")
        .contains("\"oldValue\":\"School of ICT\"")
        .contains("\"newValue\":\"School of Chemistry\"");
    JsonNode phone = items.get(3);
    assertThat(phone.get("actorRole").asText()).isEqualTo("STUDENT");
    assertThat(phone.get("changes").get(0).get("newValue").asText()).isEqualTo("0987654321");
    assertThat(items.get(2).get("reason").asText()).isEqualTo("Moved program");
    for (JsonNode item : items) {
      assertThat(item.get("occurredAt").isNull()).isFalse();
    }
  }

  @Test
  @Tag("AC-S1-F03-009-02")
  void noStaffNameEmailOrAccountIdAppearsOnlyTheRole() throws Exception {
    Session student = everything("history-anonymous");

    String body = get(HISTORY + "?size=50", student).getContentAsString();

    assertThat(body)
        .doesNotContain(fx.manager().accountId().toString())
        .doesNotContain(fx.administrator().accountId().toString())
        .doesNotContain(emailOf(fx.manager().accountId()))
        .doesNotContain(emailOf(fx.administrator().accountId()))
        .doesNotContain("Fixture Staff")
        .doesNotContain(student.accountId().toString());
    JsonNode page = data(get(HISTORY + "?size=50", student));
    for (JsonNode item : page.get("items")) {
      assertThat(item.get("actorRole").asText())
          .isIn("STUDENT", "HOUSING_MANAGER", "SYSTEM_ADMINISTRATOR");
    }
  }

  @Test
  @Tag("AC-S1-F03-009-03")
  void signInLockoutPasswordAndSessionEventsNeverAppear() throws Exception {
    Session student = fx.approved("history-security");
    String email = emailOf(student.accountId());
    for (int i = 0; i < 6; i++) {
      try {
        signIn.signIn(email, "a wrong passphrase");
      } catch (RuntimeException expected) {
        // failed sign-ins and the lockout are audited on the account
      }
    }
    assertThat(
            post(
                    "/api/me/password",
                    student,
                    Map.of(
                        "currentPassword",
                        TestSessions.PASSWORD,
                        "newPassword",
                        "an even longer passphrase"))
                .getStatus())
        .isIn(200, 204);

    JsonNode page = data(get(HISTORY + "?size=50", student));

    assertThat(events(page)).containsExactly("PROFILE_APPROVED", "PROFILE_SUBMITTED");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_event WHERE target_id = ? AND event_type IN"
                    + " ('LOGIN_LOCKED', 'PASSWORD_CHANGED', 'SESSIONS_REVOKED')",
                Long.class,
                student.accountId().toString()))
        .as("the security events exist, on the account")
        .isPositive();
  }

  @Test
  @Tag("AC-S1-F03-009-04")
  @Tag("BR-AUTH-04")
  void anotherStudentsIdentifierIsRefusedAndOnlyOwnEntriesAreReturned() throws Exception {
    Session a = fx.approved("history-a");
    Session b = everything("history-b");

    MockHttpServletResponse withB = get(HISTORY + "?accountId=" + b.accountId(), a);
    assertThat(withB.getStatus()).isEqualTo(400);
    assertThat(withB.getContentAsString()).doesNotContain("School of Chemistry");
    assertThat(get(HISTORY + "?studentId=x", a).getStatus()).isEqualTo(400);

    JsonNode own = data(get(HISTORY, a));
    assertThat(events(own)).containsExactly("PROFILE_APPROVED", "PROFILE_SUBMITTED");
  }

  @Test
  @Tag("AC-S1-F03-009-05")
  void aStudentWithoutAProfileGetsAnEmptyPageAndAnyStateMayRead() throws Exception {
    Session none = fx.unsubmitted("history-none");
    MockHttpServletResponse empty = get(HISTORY, none);
    assertThat(empty.getStatus()).isEqualTo(200);
    assertThat(data(empty).get("items")).isEmpty();
    assertThat(data(empty).get("totalElements").asLong()).isZero();

    Session pending = fx.pending("history-pending");
    assertThat(events(data(get(HISTORY, pending)))).containsExactly("PROFILE_SUBMITTED");
    Session rejected = fx.rejected("history-rejected");
    JsonNode page = data(get(HISTORY, rejected));
    assertThat(events(page)).containsExactly("PROFILE_REJECTED", "PROFILE_SUBMITTED");
    assertThat(page.get("items").get(0).get("reason").asText()).isEqualTo("Photo missing");
  }

  @Test
  @Tag("AC-S1-F03-009-02")
  void everyProfileAuditRowCarriesTheActorRoleAndFieldLevelValues() throws Exception {
    Session student = everything("audit-shape");
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT event_type, target_type, new_values::text AS new FROM audit_event"
                + " WHERE target_id = ? AND event_type LIKE 'PROFILE_%'",
            student.accountId().toString());
    assertThat(rows).isNotEmpty();
    for (Map<String, Object> row : rows) {
      assertThat(row.get("target_type")).isEqualTo("STUDENT_PROFILE");
      JsonNode values = json.readTree((String) row.get("new"));
      assertThat(values.has("actorRole")).as(row.get("event_type").toString()).isTrue();
    }
  }
}
