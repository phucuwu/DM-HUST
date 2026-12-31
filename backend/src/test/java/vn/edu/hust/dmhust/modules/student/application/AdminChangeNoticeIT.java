package vn.edu.hust.dmhust.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.edu.hust.dmhust.modules.student.application.CorrectionRequestIT.OWN;
import static vn.edu.hust.dmhust.modules.student.application.CorrectionRequestIT.QUEUE;
import static vn.edu.hust.dmhust.modules.student.application.CorrectionRequestIT.changes;
import static vn.edu.hust.dmhust.modules.student.application.CorrectionRequestIT.request;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;
import vn.edu.hust.dmhust.modules.student.StudentFixtures;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** S1-F03 T054: the notice of administrator changes on the student home (US-S1-F03-010). */
class AdminChangeNoticeIT extends StudentApiIT {

  private JsonNode notice(Session student) throws Exception {
    return data(get("/api/me/home", student)).get("adminChangeNotice");
  }

  private void correct(Session student, String faculty) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("version", fx.version(student.accountId()));
    body.put("faculty", faculty);
    assertThat(patch("/api/students/" + student.accountId(), fx.administrator(), body).getStatus())
        .isEqualTo(200);
  }

  private Instant latestChange(Session student) {
    return jdbc.queryForObject(
            "SELECT max(occurred_at) FROM audit_event WHERE target_id = ? AND event_type IN"
                + " ('PROFILE_CORRECTED', 'CORRECTION_REQUEST_APPROVED')",
            java.sql.Timestamp.class,
            student.accountId().toString())
        .toInstant();
  }

  @Test
  @Tag("AC-S1-F03-010-01")
  void theHomeShowsTheDateOfTheLatestAdministratorChange() throws Exception {
    Session direct = fx.approved("notice-direct");
    correct(direct, "School of Biology");
    assertThat(Instant.parse(notice(direct).get("changedAt").asText()))
        .isEqualTo(latestChange(direct));

    Session viaRequest = fx.approved("notice-request");
    String id =
        data(post(OWN, viaRequest, request(changes("faculty", "Asked"), "reason")))
            .get("requestId")
            .asText();
    assertThat(notice(viaRequest).isNull()).as("a request alone").isTrue();
    assertThat(post(QUEUE + "/" + id + "/approve", fx.administrator(), null).getStatus())
        .isEqualTo(200);
    assertThat(Instant.parse(notice(viaRequest).get("changedAt").asText()))
        .isEqualTo(latestChange(viaRequest));
  }

  @Test
  @Tag("AC-S1-F03-010-02")
  void aChangeAtTheExactHistoryViewTimeIsAlreadySeen() throws Exception {
    Session student = fx.approved("notice-equal");
    correct(student, "School of Biology");
    jdbc.update(
        "UPDATE student SET history_last_viewed_at = ? WHERE account_id = ?",
        java.sql.Timestamp.from(latestChange(student)),
        student.accountId());
    assertThat(notice(student).isNull()).isTrue();
  }

  @Test
  @Tag("AC-S1-F03-010-02")
  void openingTheHistoryClearsTheNoticeUntilTheNextChange() throws Exception {
    Session student = fx.approved("notice-clear");
    correct(student, "School of Biology");
    assertThat(notice(student).isNull()).isFalse();

    assertThat(get("/api/me/student-profile/history", student).getStatus()).isEqualTo(200);
    assertThat(notice(student).isNull()).isTrue();

    correct(student, "School of Geology");
    assertThat(Instant.parse(notice(student).get("changedAt").asText()))
        .isEqualTo(latestChange(student));
  }

  @Test
  @Tag("AC-S1-F03-010-03")
  void ownEditsAndTheHousingManagersDecisionsRaiseNoNotice() throws Exception {
    Map<String, Object> profile = StudentFixtures.profile("Student notice-none");
    Session student = fx.pending("notice-none", profile);
    fx.review(student.accountId(), "reject", "Blurred photo");
    assertThat(put("/api/me/student-profile", student, profile).getStatus()).isEqualTo(200);
    fx.review(student.accountId(), "approve", null);
    profile.put("phone", "0911222333");
    assertThat(put("/api/me/student-profile", student, profile).getStatus()).isEqualTo(200);

    assertThat(notice(student).isNull()).isTrue();
  }
}
