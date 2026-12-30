package vn.edu.hust.dmhust.modules.accommodation.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.accommodation.support.AccommodationWebIT;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** S2-F14 T141: {@code GET /api/me/home} on a real assignment (OPEN-11, contract C-08). */
class StudentHomeRoomApiIT extends AccommodationWebIT {

  @Test
  @Tag("AC-S2-F14-008-03")
  @Tag("BR-RM-40")
  void aResidentSeesAnAssignedRoomAndAnotherStudentDoesNot() throws Exception {
    Session resident = students.approved("home-resident");
    Session other = students.approved("home-other");
    assertThat(room(resident).get("state").asText()).isEqualTo("UNASSIGNED");

    // Past the expected end without a checkout: the student still holds the room.
    fixtures.assignment(
        fixtures.room(),
        resident.accountId(),
        "CHECKED_IN",
        LocalDate.of(2026, 1, 5),
        LocalDate.of(2026, 6, 30));

    assertThat(room(resident).get("state").asText()).isEqualTo("ASSIGNED");
    assertThat(room(resident).size()).isEqualTo(1);
    assertThat(room(other).get("state").asText()).isEqualTo("UNASSIGNED");
  }

  private JsonNode room(Session student) throws Exception {
    Response home = call(HttpMethod.GET, "/api/me/home", student, null);
    assertThat(home.status()).isEqualTo(200);
    return home.data().get("room");
  }
}
