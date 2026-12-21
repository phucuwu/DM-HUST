package vn.edu.hust.dmhust.modules.application.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;
import vn.edu.hust.dmhust.modules.application.support.Race;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;

/** S2-F13 S4: concurrent appeal commands on PostgreSQL. */
class AppealRaceIT extends ApplicationWebIT {

  @Test
  @Tag("AC-S2-F13-008-04")
  void twoStaffDecidingOneAppealTogetherGiveOneDecision() throws Exception {
    for (int round = 0; round < 5; round++) {
      Appealed a = appealed(openIntake());
      var other = otherStaff();
      List<Callable<Response>> actions =
          List.of(
              () -> uphold(HousingPrincipals.ACCOMMODATION_STAFF.auth(), a.appeal(), 0, 0),
              () -> dismiss(other, a.appeal(), "Không đủ căn cứ"));

      List<Response> results = Race.run(actions);

      assertThat(results).extracting(Response::status).containsExactlyInAnyOrder(200, 409);
      results.stream()
          .filter(r -> r.status() == 409)
          .forEach(r -> assertThat(r.errorCode()).isEqualTo("APPEAL_DECIDED"));
      String decided = scalar("SELECT status FROM application_appeal WHERE id = ?", a.appeal());
      assertThat(status(a.application()))
          .isEqualTo(decided.equals("UPHELD") ? "APPROVED" : "REJECTED");
      assertThat(reviews(a.application())).isEqualTo(decided.equals("UPHELD") ? 2 : 1);
    }
  }

  @Test
  @Tag("AC-S2-F13-008-01")
  void twoAppealsFiledTogetherAgainstOneRejectionGiveOne() throws Exception {
    for (int round = 0; round < 5; round++) {
      Student student = eligibleStudent();
      Response s = submitted(student, openIntake());
      reject(s.id(), 1, "Thiếu giấy tờ");
      List<Callable<Response>> actions =
          List.of(
              () -> fileAppeal(student, s.id(), "Tôi có giấy tờ"),
              () -> fileAppeal(student, s.id(), "Tôi có giấy xác nhận"));

      List<Response> results = Race.run(actions);

      assertThat(results).extracting(Response::status).containsExactlyInAnyOrder(201, 409);
      results.stream()
          .filter(r -> r.status() == 409)
          .forEach(r -> assertThat(r.errorCode()).isEqualTo("APPEAL_EXISTS"));
      assertThat(count("SELECT count(*) FROM application_appeal WHERE application_id = ?", s.id()))
          .isEqualTo(1);
    }
  }
}
