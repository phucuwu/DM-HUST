package vn.edu.hust.dmhust.modules.application.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.hust.dmhust.modules.application.application.review.ManageReviewHandler;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;

/** S2-F13 T062: applications left unreviewed at the review deadline are rejected. */
class ReviewDeadlineJobIT extends ApplicationWebIT {

  @Autowired ManageReviewHandler reviews;

  private void runJob() {
    while (reviews.rejectOverdue(100) == 100) {
      // drain
    }
  }

  @Test
  @Tag("AC-S2-F13-005-08")
  void unreviewedApplicationsAreRejectedAtTheDeadlineAndOthersAreKept() {
    UUID intake = openIntake();
    UUID other = openIntake();
    Response submitted = submitted(eligibleStudent(), intake);
    Student editor = eligibleStudent();
    Response underReview = submitted(editor, intake);
    approve(underReview.id(), 1, 0, 0);
    edit(editor, underReview.id(), editJson(2, STAY_START, STAY_END));
    Response approved = submitted(eligibleStudent(), intake);
    approve(approved.id(), 1, 0, 0);
    Response rejected = submitted(eligibleStudent(), intake);
    reject(rejected.id(), 1, "Thiếu giấy tờ");
    Student leaver = eligibleStudent();
    Response withdrawn = submitted(leaver, intake);
    withdraw(leaver, withdrawn.id(), 1, null);
    Response elsewhere = submitted(eligibleStudent(), other);
    assertThat(status(underReview.id())).isEqualTo("UNDER_REVIEW");

    java.time.Instant deadline = NOW.minusSeconds(3_600);
    closeWindow(intake, deadline.minusSeconds(7 * 86_400), deadline);
    runJob();

    for (UUID id : new UUID[] {submitted.id(), underReview.id()}) {
      assertThat(status(id)).isEqualTo("REJECTED");
      var row =
          jdbc.queryForMap(
              "SELECT reason, decided_by, decided_at, appeal_open_until FROM application_review"
                  + " WHERE application_id = ? ORDER BY application_revision DESC LIMIT 1",
              id);
      assertThat(row.get("reason")).isEqualTo("Quá hạn xét duyệt");
      assertThat(row.get("decided_by")).isNull();
      assertThat(((java.sql.Timestamp) row.get("decided_at")).toInstant()).isEqualTo(deadline);
      assertThat(((java.sql.Timestamp) row.get("appeal_open_until")).toInstant())
          .isEqualTo(java.time.Instant.parse("2026-11-28T17:00:00Z"));
    }
    assertThat(status(approved.id())).isEqualTo("APPROVED");
    assertThat(status(rejected.id())).isEqualTo("REJECTED");
    assertThat(reviews(rejected.id())).isEqualTo(1);
    assertThat(status(withdrawn.id())).isEqualTo("WITHDRAWN");
    assertThat(status(elsewhere.id())).isEqualTo("SUBMITTED");

    long rows = count("SELECT count(*) FROM application_review");
    runJob();
    assertThat(count("SELECT count(*) FROM application_review")).isEqualTo(rows);
  }

  @Test
  @Tag("AC-S2-F13-005-08")
  void theAutomaticRejectionCanBeAppealed() {
    UUID intake = openIntake();
    Student student = eligibleStudent();
    Response s = submitted(student, intake);
    closeWindow(intake, NOW.minusSeconds(8 * 86_400), NOW.minusSeconds(86_400));
    runJob();

    Response appeal = fileAppeal(student, s.id(), "Tôi chưa được xét");
    assertThat(appeal.status()).isEqualTo(201);
    assertThat(appeal.data().get("appeal").get("status").asText()).isEqualTo("PENDING");
  }

  @Test
  @Tag("AC-S2-F13-005-08")
  @Tag("AC-S2-F13-009-03")
  void moreThanOneBatchOfOverdueApplicationsIsRejectedWithParityToSingleRejection() {
    // The job scans all intakes. Drain overdue rows left by other tests before seeding this batch.
    runJob();
    UUID intake = openIntake();
    UUID manualIntake = openIntake();
    Instant deadline = NOW.minusSeconds(3_600);

    // One manual rejection as the parity reference for JSON audit keys and column shape.
    Response manual = submitted(eligibleStudent(), manualIntake);
    assertThat(reject(manual.id(), 1, "Quá hạn xét duyệt").status()).isEqualTo(200);
    Map<String, Object> manualAudit =
        jdbc.queryForMap(
            "SELECT old_values::text AS old_values, new_values::text AS new_values"
                + " FROM audit_event WHERE event_type = 'APPLICATION_REJECTED' AND target_id = ?",
            manual.id().toString());
    List<String> manualOldKeys =
        jdbc.queryForList(
            "SELECT k FROM audit_event, jsonb_object_keys(old_values) k"
                + " WHERE event_type = 'APPLICATION_REJECTED' AND target_id = ? ORDER BY k",
            String.class,
            manual.id().toString());
    List<String> manualNewKeys =
        jdbc.queryForList(
            "SELECT k FROM audit_event, jsonb_object_keys(new_values) k"
                + " WHERE event_type = 'APPLICATION_REJECTED' AND target_id = ? ORDER BY k",
            String.class,
            manual.id().toString());
    assertThat(manualAudit.get("old_values")).isNotNull();

    // Seed 105 overdue applications (55 SUBMITTED rev=1, 50 UNDER_REVIEW rev=2) directly for speed.
    UUID staff = HousingPrincipals.ACCOMMODATION_STAFF.accountId();
    List<UUID> overdueIds = new ArrayList<>(105);
    for (int i = 0; i < 105; i++) {
      UUID studentId = UUID.randomUUID();
      UUID appId = UUID.randomUUID();
      overdueIds.add(appId);
      boolean underReview = i >= 55;
      jdbc.update(
          "INSERT INTO user_account (id, login_email, classification, password_hash,"
              + " must_change_password, is_active, created_at, updated_at, version)"
              + " VALUES (?, ?, 'STUDENT', 'fixture-not-a-hash', false, true, now(), now(), 0)",
          studentId,
          "batch-" + studentId + "@example.test");
      jdbc.update(
          "INSERT INTO student (account_id, student_id, full_name, enrollment_status,"
              + " profile_status, submitted_at, reviewed_at, reviewed_by, reviewed_by_role,"
              + " created_at, updated_at)"
              + " VALUES (?, ?, 'Batch Student', 'STUDYING', 'APPROVED', now(), now(), ?,"
              + " 'HOUSING_MANAGER', now(), now())",
          studentId,
          String.format("BT%06d", i),
          staff);
      jdbc.update(
          "INSERT INTO accommodation_application (id, reference, intake_id, student_account_id,"
              + " status, stay_start, stay_end, preferences, claims_disability, claims_hardship,"
              + " declaration_accepted, submitted_at, application_time, revision)"
              + " VALUES (?, ?, ?, ?, ?, ?, ?, 'Batch pref', false, true, true, ?, ?, ?)",
          appId,
          String.format("APP-B-%06d", i),
          intake,
          studentId,
          underReview ? "UNDER_REVIEW" : "SUBMITTED",
          STAY_START,
          STAY_END,
          Timestamp.from(NOW.minusSeconds(20 * 86_400L - i)),
          Timestamp.from(NOW.minusSeconds(20 * 86_400L - i)),
          underReview ? 2L : 1L);
    }

    closeWindow(intake, deadline.minusSeconds(7 * 86_400), deadline);

    int firstBatch = reviews.rejectOverdue(100);
    int secondBatch = reviews.rejectOverdue(100);
    int thirdBatch = reviews.rejectOverdue(100);
    assertThat(firstBatch).isEqualTo(100);
    assertThat(secondBatch).isEqualTo(5);
    assertThat(thirdBatch).isZero();

    // Verify all 105 applications updated with exact revision increment.
    assertThat(
            count(
                "SELECT count(*) FROM accommodation_application"
                    + " WHERE intake_id = ? AND status = 'REJECTED'",
                intake))
        .isEqualTo(105);
    assertThat(
            count(
                "SELECT count(*) FROM accommodation_application"
                    + " WHERE intake_id = ? AND revision IN (2, 3)",
                intake))
        .isEqualTo(105);

    // Verify all 105 review rows match deadline rejection invariants.
    assertThat(
            count(
                "SELECT count(*) FROM application_review r"
                    + " JOIN accommodation_application a ON a.id = r.application_id"
                    + " WHERE a.intake_id = ?"
                    + " AND r.decision = 'REJECTED'"
                    + " AND r.reason = 'Quá hạn xét duyệt'"
                    + " AND r.disability_point = 0 AND r.hardship_point = 0"
                    + " AND r.evidence_refs = '[]'::jsonb"
                    + " AND r.via_appeal_id IS NULL"
                    + " AND r.decided_by IS NULL"
                    + " AND r.decided_at = ?"
                    + " AND r.appeal_open_until = ?"
                    + " AND r.application_revision = a.revision - 1",
                intake,
                Timestamp.from(deadline),
                Timestamp.from(Instant.parse("2026-11-28T17:00:00Z"))))
        .isEqualTo(105);

    // Verify all 105 audit rows match SYSTEM actor and exact JSON key parity with single reject.
    long auditCount =
        count(
            "SELECT count(*) FROM audit_event e"
                + " JOIN accommodation_application a ON a.id::text = e.target_id"
                + " WHERE a.intake_id = ?"
                + " AND e.event_type = 'APPLICATION_REJECTED'"
                + " AND e.target_type = 'APPLICATION'"
                + " AND e.actor_type = 'SYSTEM'"
                + " AND e.actor_account_id IS NULL"
                + " AND e.domain = 'APPLICATION'"
                + " AND e.actor_role = 'SYSTEM'"
                + " AND e.effective_at = ?"
                + " AND e.outcome = 'SUCCESS'",
            intake,
            Timestamp.from(deadline));
    assertThat(auditCount).isEqualTo(105);
    assertThat(
            count(
                "SELECT count(*) FROM application_outcome o"
                    + " JOIN accommodation_application a ON a.id::text = o.record_ref"
                    + " WHERE a.intake_id = ?"
                    + " AND o.record_type = 'APPLICATION'"
                    + " AND o.kind = 'APPLICATION_REJECTED'"
                    + " AND o.recorded_at = ?",
                intake,
                Timestamp.from(deadline)))
        .isEqualTo(105);

    UUID sample = overdueIds.get(104);
    List<String> sampleOldKeys =
        jdbc.queryForList(
            "SELECT k FROM audit_event, jsonb_object_keys(old_values) k"
                + " WHERE event_type = 'APPLICATION_REJECTED' AND target_id = ? ORDER BY k",
            String.class,
            sample.toString());
    List<String> sampleNewKeys =
        jdbc.queryForList(
            "SELECT k FROM audit_event, jsonb_object_keys(new_values) k"
                + " WHERE event_type = 'APPLICATION_REJECTED' AND target_id = ? ORDER BY k",
            String.class,
            sample.toString());
    assertThat(sampleOldKeys).isEqualTo(manualOldKeys);
    assertThat(sampleNewKeys).isEqualTo(manualNewKeys);
    assertThat(
            scalar(
                "SELECT old_values->>'status' FROM audit_event"
                    + " WHERE event_type = 'APPLICATION_REJECTED' AND target_id = ?",
                sample.toString()))
        .isEqualTo("UNDER_REVIEW");
    assertThat(
            scalar(
                "SELECT new_values->>'status' FROM audit_event"
                    + " WHERE event_type = 'APPLICATION_REJECTED' AND target_id = ?",
                sample.toString()))
        .isEqualTo("REJECTED");
  }
}
