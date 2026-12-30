package vn.edu.hust.dmhust.modules.application.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.accommodation.support.AccommodationFixtures;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;

/** S2-F13 T036 and T038: submitting an application (US-S2-F13-002). */
class ApplicationSubmitIT extends ApplicationWebIT {

  @Test
  @Tag("AC-S2-F13-002-01")
  @Tag("BR-AUTH-03")
  void aValidSubmissionIsRecordedWithoutAReservation() {
    Student student = eligibleStudent();
    UUID intake = openIntake();

    Response r = submit(student, submitJson(intake));

    assertThat(r.status()).isEqualTo(201);
    assertThat(r.data().get("reference").asText()).matches("APP-2026-\\d{6}");
    assertThat(r.data().get("status").asText()).isEqualTo("SUBMITTED");
    assertThat(r.data().get("revision").asLong()).isEqualTo(1);
    assertThat(r.data().get("submittedAt").asText()).isEqualTo(NOW.toString());
    assertThat(r.data().get("applicationTime").asText()).isEqualTo(NOW.toString());
    assertThat(r.data().get("claimsHardship").asBoolean()).isTrue();
    assertThat(r.data().get("preferences").asText()).isEqualTo("Gần thư viện");
    assertThat(r.data().get("allocated").asBoolean()).isFalse();
    assertThat(applications(student.id())).isEqualTo(1);
    assertThat(count("SELECT count(*) FROM application_revision WHERE application_id = ?", r.id()))
        .isEqualTo(1);
    assertThat(
            count(
                "SELECT count(*) FROM room_assignment WHERE student_account_id = ?", student.id()))
        .isZero();
  }

  @Test
  @Tag("AC-S2-F13-002-02")
  @Tag("BR-AUTH-03")
  void ineligibleStudentsAreRefusedAndNothingIsRecorded() {
    UUID intake = openIntake();
    record Case(Student student, String gate) {}
    for (Case c :
        new Case[] {
          new Case(student("STUDYING", "APPROVED", false), "ACCOUNT_INACTIVE"),
          new Case(student("ON_LEAVE", "APPROVED", true), "NOT_STUDYING"),
          new Case(student("GRADUATED", "APPROVED", true), "NOT_STUDYING"),
          new Case(student("WITHDRAWN", "APPROVED", true), "NOT_STUDYING"),
          new Case(student(null, "APPROVED", true), "NOT_STUDYING")
        }) {
      Response r = submit(c.student(), submitJson(intake));
      assertThat(r.status()).as(c.gate()).isEqualTo(409);
      assertThat(r.errorCode()).isEqualTo("STUDENT_NOT_ELIGIBLE");
      assertThat(r.detailCodes()).containsExactly(c.gate());
      assertThat(applications(c.student().id())).isZero();
    }

    // The pre-approval filter (S1-F02) refuses a pending profile before the handler.
    Student pending = student("STUDYING", "PENDING", true);
    Response r = submit(pending, submitJson(intake));
    assertThat(r.status()).isEqualTo(403);
    assertThat(r.errorCode()).isEqualTo("PROFILE_NOT_APPROVED");
    assertThat(applications(pending.id())).isZero();
  }

  @Test
  @Tag("AC-S2-F13-002-03")
  @Tag("AC-S2-F13-001-03")
  void submissionsAreAcceptedOnlyInsideTheWindow() {
    Student student = eligibleStudent();
    UUID[] refused = {
      intake(NOW.minusSeconds(86_400), NOW.plusSeconds(86_400), false, false),
      intake(NOW.minusSeconds(86_400), NOW.plusSeconds(86_400), true, true),
      intake(NOW.plusSeconds(1), NOW.plusSeconds(86_400), true, false),
      intake(NOW.minusSeconds(86_400), NOW, true, false),
      intake(NOW.minusSeconds(86_400), NOW.minusSeconds(1), true, false)
    };
    for (UUID intake : refused) {
      Response r = submit(student, submitJson(intake));
      assertThat(r.status()).isEqualTo(409);
      assertThat(r.errorCode()).isEqualTo("INTAKE_NOT_OPEN");
    }
    assertThat(applications(student.id())).isZero();

    UUID lastMoment = intake(NOW.minusSeconds(86_400), NOW.plusNanos(1_000), true, false);
    assertThat(submit(student, submitJson(lastMoment)).status()).isEqualTo(201);
  }

  @Test
  @Tag("AC-S2-F13-002-04")
  void theStayMustLieInsideTheIntakesDates() {
    UUID intake = openIntake();
    assertThat(submit(eligibleStudent(), submitJson(intake, STAY_START, STAY_END)).status())
        .as("equal")
        .isEqualTo(201);
    assertThat(
            submit(
                    eligibleStudent(),
                    submitJson(intake, LocalDate.of(2027, 2, 1), LocalDate.of(2027, 3, 31)))
                .status())
        .as("shorter, inside")
        .isEqualTo(201);

    Student student = eligibleStudent();
    Response early = submit(student, submitJson(intake, STAY_START.minusDays(1), STAY_END));
    Response late = submit(student, submitJson(intake, STAY_START, STAY_END.plusDays(1)));
    assertThat(early.errorCode()).isEqualTo("STAY_OUTSIDE_INTAKE");
    assertThat(late.errorCode()).isEqualTo("STAY_OUTSIDE_INTAKE");

    Response reversed = submit(student, submitJson(intake, STAY_END, STAY_START));
    assertThat(reversed.status()).isEqualTo(400);
    assertThat(applications(student.id())).isZero();
  }

  @Test
  @Tag("AC-S2-F13-002-05")
  void aSecondActiveApplicationInTheIntakeIsRefused() {
    Student student = eligibleStudent();
    UUID intake = openIntake();
    UUID first = submitted(student, intake).id();

    Response second = submit(student, submitJson(intake));
    assertThat(second.status()).isEqualTo(409);
    assertThat(second.errorCode()).isEqualTo("APPLICATION_ACTIVE_EXISTS");

    setStatus(first, "UNDER_REVIEW");
    assertThat(submit(student, submitJson(intake)).errorCode())
        .as("an application under review still counts")
        .isEqualTo("APPLICATION_ACTIVE_EXISTS");

    setStatus(first, "APPROVED");
    assertThat(submit(student, submitJson(intake)).errorCode())
        .as("an unallocated approval still counts")
        .isEqualTo("APPLICATION_ACTIVE_EXISTS");

    setStatus(first, "REJECTED");
    Response afterRejection = submit(student, submitJson(intake));
    assertThat(afterRejection.status()).as("a rejection does not count").isEqualTo(201);

    setStatus(afterRejection.id(), "WITHDRAWN");
    assertThat(submit(student, submitJson(intake)).status())
        .as("a withdrawal does not count")
        .isEqualTo(201);
    assertThat(applications(student.id())).isEqualTo(3);
  }

  @Test
  @Tag("AC-S2-F13-002-09")
  void aPendingAppealInTheIntakeBlocksANewApplication() {
    Student student = eligibleStudent();
    UUID intake = openIntake();
    UUID rejected = submitted(student, intake).id();
    pendingAppeal(rejected);

    Response r = submit(student, submitJson(intake));

    assertThat(r.status()).isEqualTo(409);
    assertThat(r.errorCode()).isEqualTo("APPEAL_PENDING");
    assertThat(applications(student.id())).isEqualTo(1);

    jdbc.update(
        "UPDATE application_appeal SET status = 'DISMISSED', decided_at = now(), decided_by = ?"
            + " WHERE application_id = ?",
        vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals.ACCOMMODATION_STAFF
            .accountId(),
        rejected);
    assertThat(submit(student, submitJson(intake)).status())
        .as("once decided, the normal checks apply")
        .isEqualTo(201);
  }

  /** T038: an overlapping room assignment refuses the submission (2.05's real probe, #131). */
  @Test
  @Tag("AC-S2-F13-002-06")
  void aStayOverlappingTheStudentsAssignmentIsRefused() {
    Student student = eligibleStudent();
    UUID intake = openIntake();
    AccommodationFixtures accommodation = new AccommodationFixtures(jdbc);
    accommodation.assignment(
        accommodation.room(),
        student.id(),
        "ALLOCATED",
        LocalDate.of(2026, 9, 1),
        LocalDate.of(2027, 1, 1));

    Response r = submit(student, submitJson(intake));
    assertThat(r.status()).isEqualTo(409);
    assertThat(r.errorCode()).isEqualTo("ASSIGNMENT_STAY_OVERLAP");

    Response after = submit(student, submitJson(intake, LocalDate.of(2027, 1, 2), STAY_END));
    assertThat(after.status()).as("the next day is free").isEqualTo(201);
  }

  @Test
  @Tag("AC-S2-F13-002-06")
  void bothEndsCountForAllocatedAndCheckedInAndEndedAssignmentsDoNotBlock() {
    UUID intake = openIntake();
    AccommodationFixtures accommodation = new AccommodationFixtures(jdbc);
    for (String status : new String[] {"ALLOCATED", "CHECKED_IN"}) {
      Student before = eligibleStudent();
      accommodation.assignment(
          accommodation.room(), before.id(), status, STAY_START.minusMonths(2), STAY_START);
      assertThat(submit(before, submitJson(intake)).errorCode())
          .as(status + " ending on the first requested day")
          .isEqualTo("ASSIGNMENT_STAY_OVERLAP");

      Student later = eligibleStudent();
      accommodation.assignment(
          accommodation.room(), later.id(), status, STAY_END, STAY_END.plusMonths(2));
      assertThat(submit(later, submitJson(intake)).errorCode())
          .as(status + " starting on the last requested day")
          .isEqualTo("ASSIGNMENT_STAY_OVERLAP");
      assertThat(applications(before.id()) + applications(later.id())).isZero();
    }
    for (String status : new String[] {"CHECKED_OUT", "CANCELLED"}) {
      Student student = eligibleStudent();
      accommodation.assignment(
          accommodation.room(), student.id(), status, STAY_START, STAY_START.plusMonths(1));
      assertThat(submit(student, submitJson(intake)).status()).as(status).isEqualTo(201);
    }
  }

  @Test
  @Tag("AC-S2-F13-002-06")
  void anEditThatOverlapsTheAssignmentIsRefused() {
    Student student = eligibleStudent();
    AccommodationFixtures accommodation = new AccommodationFixtures(jdbc);
    LocalDate march = LocalDate.of(2027, 3, 1);
    accommodation.assignment(
        accommodation.room(), student.id(), "ALLOCATED", STAY_START, march.minusDays(1));
    UUID id = submit(student, submitJson(openIntake(), march, STAY_END)).id();

    Response r = edit(student, id, editJson(1, march.minusDays(1), STAY_END));

    assertThat(r.status()).isEqualTo(409);
    assertThat(r.errorCode()).isEqualTo("ASSIGNMENT_STAY_OVERLAP");
    assertThat(edit(student, id, editJson(1, march.plusDays(1), STAY_END)).status()).isEqualTo(200);
  }

  @Test
  @Tag("AC-S2-F13-002-01")
  void theDeclarationMustBeAcceptedAndTheIntakeMustExist() {
    Student student = eligibleStudent();
    UUID intake = openIntake();
    String body =
        submitJson(intake).replace("\"declarationAccepted\":true", "\"declarationAccepted\":false");

    assertThat(submit(student, body).status()).isEqualTo(400);
    assertThat(submit(student, submitJson(UUID.randomUUID())).status()).isEqualTo(404);
    assertThat(applications(student.id())).isZero();
  }

  @Test
  @Tag("AC-S2-F13-002-08")
  void aClaimWithoutACurrentFileOfItsCategoryIsRefused() {
    UUID intake = openIntake();
    Student student = studentWithoutFiles();
    addFile(student.id(), "disability", NOW.minusSeconds(60));
    addFile(student.id(), "income", NOW.minusSeconds(60));

    Response r = submit(student, submitJson(intake));
    assertThat(r.status()).isEqualTo(409);
    assertThat(r.errorCode()).isEqualTo("EVIDENCE_REQUIRED");

    addFile(student.id(), "hardship-household", NOW.minusSeconds(60));
    removeFile(student.id(), "hardship-household", NOW.minusSeconds(30));
    assertThat(submit(student, submitJson(intake)).errorCode())
        .as("a removed file does not count")
        .isEqualTo("EVIDENCE_REQUIRED");
    assertThat(applications(student.id())).isZero();

    addFile(student.id(), "hardship-household", NOW.minusSeconds(10));
    assertThat(submit(student, submitJson(intake)).status()).isEqualTo(201);
  }

  @Test
  @Tag("AC-S2-F13-002-08")
  void anApplicationWithoutAClaimNeedsNoFile() {
    Student student = studentWithoutFiles();
    String body =
        submitJson(openIntake()).replace("\"claimsHardship\":true", "\"claimsHardship\":false");

    assertThat(submit(student, body).status()).isEqualTo(201);
  }
}
