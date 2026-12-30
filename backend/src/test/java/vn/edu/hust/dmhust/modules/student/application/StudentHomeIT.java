package vn.edu.hust.dmhust.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;
import vn.edu.hust.dmhust.modules.student.contract.CurrentRoomProvider;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * S1-F03 T038: the student home (US-S1-F03-006). A fake {@link CurrentRoomProvider} reports an
 * assignment for one chosen account only; with no account chosen it behaves as no provider at all.
 */
@Import(StudentHomeIT.FakeRooms.class)
class StudentHomeIT extends StudentApiIT {

  static final AtomicReference<UUID> ASSIGNED = new AtomicReference<>();

  @TestConfiguration(proxyBeanMethods = false)
  static class FakeRooms {
    @Bean
    @Primary
    CurrentRoomProvider fakeRoomProvider() {
      return (account, today) ->
          account.equals(ASSIGNED.get())
              ? Optional.of(new CurrentRoomProvider.CurrentRoom("B1", "B1-305"))
              : Optional.empty();
    }
  }

  @AfterEach
  void noAssignment() {
    ASSIGNED.set(null);
  }

  @Test
  @Tag("AC-S1-F03-006-01")
  void anApprovedStudentWithoutAnAssignmentSeesTheirSummaryAndAnUnassignedRoom() throws Exception {
    Session student = fx.approved("home");

    MockHttpServletResponse response = get("/api/me/home", student);

    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    JsonNode home = data(response);
    assertThat(home.at("/profile/fullName").asText()).isEqualTo("Student home");
    assertThat(home.at("/profile/profileStatus").asText()).isEqualTo("APPROVED");
    assertThat(home.at("/room/state").asText()).isEqualTo("UNASSIGNED");
    assertThat(home.get("room").size()).isEqualTo(1);
    assertThat(home.get("adminChangeNotice").isNull()).isTrue();
    assertThat(response.getContentAsString())
        .doesNotContain("building")
        .doesNotContain("rent")
        .doesNotContain("B1-305");
    assertThat(LocalDate.now()).isNotNull();
  }

  @Test
  @Tag("AC-S1-F03-006-02")
  @Tag("BR-AUTH-04")
  void anotherStudentsAssignmentOrIdentifierNeverReachesTheHome() throws Exception {
    Session a = fx.approved("home-a");
    Session b = fx.approved("home-b");
    ASSIGNED.set(b.accountId());
    String before = get("/api/me/home", a).getContentAsString();
    assertThat(before).contains("UNASSIGNED").doesNotContain("B1-305");

    String bStudentId = data(get("/api/me/student-profile", b)).get("studentId").asText();
    for (String query : new String[] {"?accountId=" + b.accountId(), "?studentId=" + bStudentId}) {
      MockHttpServletResponse response = get("/api/me/home" + query, a);
      assertThat(response.getStatus()).as(query).isEqualTo(400);
      assertThat(response.getContentAsString())
          .doesNotContain(bStudentId)
          .doesNotContain("Student home-b")
          .doesNotContain("B1-305");
    }
    assertThat(get("/api/me/home", a).getContentAsString()).isEqualTo(before);
  }
}
