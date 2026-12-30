package vn.edu.hust.dmhust.modules.application.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.hust.dmhust.modules.application.application.review.ManageReviewHandler;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;

/** S2-F13 T071: each review and appeal write leaves one audit entry. */
class ReviewAuditIT extends ApplicationWebIT {

  @Autowired ManageReviewHandler reviews;

  private String auditField(String event, UUID target, String column) {
    return scalar(
        "SELECT " + column + "::text FROM audit_event WHERE event_type = ? AND target_id = ?",
        event,
        target.toString());
  }

  @Test
  @Tag("AC-S2-F13-009-03")
  void decisionsAndAppealsAreAuditedWithActorAndValues() {
    String staff = HousingPrincipals.ACCOMMODATION_STAFF.accountId().toString();
    Response approved = submitted(eligibleStudent(), openIntake());
    approve(approved.id(), 1, 0, 1);
    Appealed upheld = appealed(openIntake());
    uphold(HousingPrincipals.ACCOMMODATION_STAFF.auth(), upheld.appeal(), 0, 0);
    Appealed dismissed = appealed(openIntake());
    dismiss(HousingPrincipals.ACCOMMODATION_STAFF.auth(), dismissed.appeal(), "Không đủ");

    assertThat(audit("APPLICATION_APPROVED", approved.id())).isEqualTo(1);
    assertThat(auditField("APPLICATION_APPROVED", approved.id(), "actor_account_id"))
        .isEqualTo(staff);
    assertThat(auditField("APPLICATION_APPROVED", approved.id(), "old_values"))
        .contains("SUBMITTED");
    assertThat(auditField("APPLICATION_APPROVED", approved.id(), "new_values"))
        .contains("APPROVED")
        .contains("\"hardshipPoint\": 1");
    assertThat(audit("APPLICATION_REJECTED", upheld.application())).isEqualTo(1);
    assertThat(audit("APPEAL_FILED", upheld.appeal())).isEqualTo(1);
    assertThat(auditField("APPEAL_FILED", upheld.appeal(), "actor_account_id"))
        .isEqualTo(upheld.student().id().toString());
    assertThat(audit("APPEAL_UPHELD", upheld.appeal())).isEqualTo(1);
    assertThat(auditField("APPEAL_UPHELD", upheld.appeal(), "new_values")).contains("UPHELD");
    assertThat(audit("APPEAL_DISMISSED", dismissed.appeal())).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F13-009-03")
  void theAutomaticRejectionIsAuditedWithoutAnAccount() {
    UUID intake = openIntake();
    Response s = submitted(eligibleStudent(), intake);
    closeWindow(intake, NOW.minusSeconds(8 * 86_400), NOW.minusSeconds(86_400));
    while (reviews.rejectOverdue(100) == 100) {
      // drain
    }

    assertThat(audit("APPLICATION_REJECTED", s.id())).isEqualTo(1);
    assertThat(auditField("APPLICATION_REJECTED", s.id(), "actor_account_id")).isNull();
    assertThat(auditField("APPLICATION_REJECTED", s.id(), "actor_type")).isEqualTo("SYSTEM");
  }

  @Test
  @Tag("AC-S2-F13-009-03")
  void everyReviewAndAppealRowNamesItsDomainAndRole() {
    Response approved = submitted(eligibleStudent(), openIntake());
    approve(approved.id(), 1, 0, 0);
    Appealed upheld = appealed(openIntake());
    uphold(HousingPrincipals.ACCOMMODATION_STAFF.auth(), upheld.appeal(), 0, 0);
    Appealed dismissed = appealed(openIntake());
    dismiss(HousingPrincipals.ACCOMMODATION_STAFF.auth(), dismissed.appeal(), "Không đủ");
    UUID intake = openIntake();
    Response overdue = submitted(eligibleStudent(), intake);
    closeWindow(intake, NOW.minusSeconds(8 * 86_400), NOW.minusSeconds(86_400));
    while (reviews.rejectOverdue(100) == 100) {
      // drain
    }

    context("APPLICATION_APPROVED", approved.id(), "ACCOMMODATION_STAFF");
    context("APPLICATION_REJECTED", upheld.application(), "ACCOMMODATION_STAFF");
    context("APPEAL_FILED", upheld.appeal(), "STUDENT");
    context("APPEAL_UPHELD", upheld.appeal(), "ACCOMMODATION_STAFF");
    context("APPEAL_DISMISSED", dismissed.appeal(), "ACCOMMODATION_STAFF");
    context("APPLICATION_REJECTED", overdue.id(), "SYSTEM");
    assertThat(auditField("APPEAL_UPHELD", upheld.appeal(), "corrects_event_id"))
        .isNotNull()
        .isEqualTo(auditField("APPLICATION_REJECTED", upheld.application(), "id"));
    assertThat(auditField("APPEAL_DISMISSED", dismissed.appeal(), "corrects_event_id")).isNull();
    assertThat(
            count(
                "SELECT count(*) FROM audit_event WHERE event_type = 'APPLICATION_REJECTED'"
                    + " AND target_id = ? AND effective_at = ?",
                overdue.id().toString(),
                java.sql.Timestamp.from(NOW.minusSeconds(86_400))))
        .as("the automatic rejection takes effect at the review deadline")
        .isEqualTo(1);
  }

  private void context(String event, UUID target, String role) {
    assertThat(auditField(event, target, "domain")).isEqualTo("APPLICATION");
    assertThat(auditField(event, target, "actor_role")).isEqualTo(role);
  }

  @Test
  @Tag("AC-S2-F13-009-03")
  void aRefusedDecisionWritesNoBusinessRow() {
    Student student = eligibleStudent();
    Response s = submitted(student, openIntake());
    setEnrollment(student.id(), "ON_LEAVE");

    approve(s.id(), 1, 0, 0);
    approve(s.id(), 7, 0, 0);
    reject(s.id(), 1, " ");

    assertThat(reviews(s.id())).isZero();
    assertThat(status(s.id())).isEqualTo("SUBMITTED");
    assertThat(
            count(
                "SELECT count(*) FROM audit_event WHERE target_id = ?"
                    + " AND event_type IN ('APPLICATION_APPROVED', 'APPLICATION_REJECTED')"
                    + " AND outcome <> 'REJECTED'",
                s.id().toString()))
        .isZero();
  }
}
