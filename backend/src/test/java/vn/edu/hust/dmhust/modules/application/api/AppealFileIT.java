package vn.edu.hust.dmhust.modules.application.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;

/** S2-F13 T066: a student appeals a rejection. */
class AppealFileIT extends ApplicationWebIT {

  private Response rejected(Student student, UUID intake) {
    Response s = submitted(student, intake);
    reject(s.id(), 1, "Thiếu giấy tờ");
    return s;
  }

  @Test
  @Tag("AC-S2-F13-008-01")
  @Tag("AC-S2-F13-008-03")
  void anAppealIsRecordedEvenAfterClosureAndTheRejectionStays() {
    UUID intake = openIntake();
    Student student = eligibleStudent();
    Response s = rejected(student, intake);
    closeWindow(intake, NOW.minusSeconds(3_600), NOW.plusSeconds(6 * 86_400));

    Response r = fileAppeal(student, s.id(), "Tôi có giấy xác nhận");

    assertThat(r.status()).isEqualTo(201);
    assertThat(r.data().get("status").asText()).isEqualTo("REJECTED");
    assertThat(r.data().get("appeal").get("status").asText()).isEqualTo("PENDING");
    assertThat(status(s.id())).isEqualTo("REJECTED");
    assertThat(
            count(
                "SELECT count(*) FROM application_appeal WHERE application_id = ?"
                    + " AND status = 'PENDING'",
                s.id()))
        .isEqualTo(1);
    assertThat(reviews(s.id())).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F13-008-01")
  void anAppealAtTheEndOfThePeriodIsRefused() {
    Student student = eligibleStudent();
    Response s = rejected(student, openIntake());
    jdbc.update(
        "UPDATE application_review SET appeal_open_until = ? WHERE application_id = ?",
        Timestamp.from(NOW),
        s.id());

    Response late = fileAppeal(student, s.id(), "Tôi có giấy tờ");
    assertThat(late.status()).isEqualTo(409);
    assertThat(late.errorCode()).isEqualTo("APPEAL_WINDOW_CLOSED");

    jdbc.update(
        "UPDATE application_review SET appeal_open_until = ? WHERE application_id = ?",
        Timestamp.from(NOW.plusMillis(1)),
        s.id());
    assertThat(fileAppeal(student, s.id(), "Tôi có giấy tờ").status()).isEqualTo(201);
  }

  @Test
  @Tag("AC-S2-F13-008-01")
  void aBlankReasonOrASecondAppealIsRefused() {
    Student student = eligibleStudent();
    Response s = rejected(student, openIntake());

    assertThat(fileAppeal(student, s.id(), "  ").status()).isEqualTo(400);
    assertThat(fileAppeal(student, s.id(), "Tôi có giấy tờ").status()).isEqualTo(201);
    Response second = fileAppeal(student, s.id(), "Lần nữa");
    assertThat(second.status()).isEqualTo(409);
    assertThat(second.errorCode()).isEqualTo("APPEAL_EXISTS");
    assertThat(count("SELECT count(*) FROM application_appeal WHERE application_id = ?", s.id()))
        .isEqualTo(1);
  }

  @Test
  void anotherStudentsApplicationIs404AndAnUnrejectedOneIsAConflict() {
    Student owner = eligibleStudent();
    Response s = rejected(owner, openIntake());
    assertThat(fileAppeal(eligibleStudent(), s.id(), "Của tôi").status()).isEqualTo(404);

    Student other = eligibleStudent();
    Response open = submitted(other, openIntake());
    Response r = fileAppeal(other, open.id(), "Sớm quá");
    assertThat(r.status()).isEqualTo(409);
    assertThat(r.errorCode()).isEqualTo("APPLICATION_STATE_CONFLICT");
  }
}
