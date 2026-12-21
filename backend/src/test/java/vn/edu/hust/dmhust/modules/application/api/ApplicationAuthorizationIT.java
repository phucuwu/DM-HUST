package vn.edu.hust.dmhust.modules.application.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals.Principal;

/** S2-F13 T047: who may call the student application routes. */
class ApplicationAuthorizationIT extends ApplicationWebIT {

  private record Route(HttpMethod method, String path, String body) {}

  private static List<Route> routes(UUID intake, UUID id) {
    return List.of(
        new Route(HttpMethod.POST, "/api/me/applications", submitJson(intake)),
        new Route(HttpMethod.GET, "/api/me/applications", null),
        new Route(HttpMethod.GET, "/api/me/applications/" + id, null),
        new Route(
            HttpMethod.PATCH, "/api/me/applications/" + id, editJson(1, STAY_START, STAY_END)),
        new Route(HttpMethod.POST, "/api/me/applications/" + id + "/withdraw", "{\"revision\":1}"));
  }

  @Test
  @Tag("AC-S2-F13-009-02")
  @Tag("BR-AUTH-04")
  void staffAreRefusedEveryStudentRoute() {
    Student student = eligibleStudent();
    UUID intake = openIntake();
    UUID id = submitted(student, intake).id();
    long rows = count("SELECT count(*) FROM accommodation_application");
    for (Principal staff :
        List.of(
            HousingPrincipals.ACCOMMODATION_STAFF,
            HousingPrincipals.SYSTEM_ADMINISTRATOR,
            HousingPrincipals.HOUSING_MANAGER,
            HousingPrincipals.FINANCE_STAFF,
            HousingPrincipals.MAINTENANCE_STAFF)) {
      for (Route route : routes(intake, id)) {
        assertThat(call(route.method(), route.path(), route.body(), staff.auth()).status())
            .as(staff.label() + " " + route)
            .isEqualTo(403);
      }
    }
    assertThat(count("SELECT count(*) FROM accommodation_application")).isEqualTo(rows);
    assertThat(read(student, id).data().get("revision").asLong()).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F13-009-02")
  @Tag("BR-AUTH-04")
  void withoutASessionEveryRouteGives401() {
    for (Route route : routes(openIntake(), UUID.randomUUID())) {
      assertThat(call(route.method(), route.path(), route.body(), null).status())
          .as(route.toString())
          .isEqualTo(401);
    }
  }

  @Test
  @Tag("AC-S2-F13-009-02")
  @Tag("BR-AUTH-04")
  void anUnsafeMethodWithoutCsrfIsRefused() throws Exception {
    Student student = eligibleStudent();
    int status =
        mvc.perform(
                MockMvcRequestBuilders.post("/api/me/applications")
                    .with(student.auth())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(submitJson(openIntake())))
            .andReturn()
            .getResponse()
            .getStatus();

    assertThat(status).isEqualTo(403);
    assertThat(applications(student.id())).isZero();
  }
}
