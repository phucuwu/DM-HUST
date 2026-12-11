package vn.edu.hust.dmhust.modules.application.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import vn.edu.hust.dmhust.modules.application.support.IntakeWebIT;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals.Principal;

/** S2-F13 T017: who may call the intake routes. */
class IntakeAuthorizationIT extends IntakeWebIT {

  private record Route(HttpMethod method, String path, String body) {}

  private List<Route> staffRoutes(UUID id) {
    String draft = draftJson(freshYear(), "Quyền", null);
    return List.of(
        new Route(HttpMethod.GET, "/api/intakes", null),
        new Route(HttpMethod.GET, "/api/intakes/" + id, null),
        new Route(HttpMethod.POST, "/api/intakes", draft),
        new Route(HttpMethod.PATCH, "/api/intakes/" + id, withVersion(draft, 0)),
        new Route(HttpMethod.POST, "/api/intakes/" + id + "/publish", versionJson(0)),
        new Route(HttpMethod.POST, "/api/intakes/" + id + "/cancel", versionJson(0)));
  }

  /**
   * Only Accommodation Staff reach the staff routes. The role grant itself is AC-S2-F13-009-01,
   * which stays blocked (OPEN-05) until the catalog change is on main; this test then gets its tag.
   */
  @Test
  void otherRolesAndStudentsAreRefusedTheStaffRoutes() {
    UUID id = draftIntake(freshYear());
    long intakes = count("SELECT count(*) FROM intake");
    for (Principal caller :
        List.of(
            HousingPrincipals.SYSTEM_ADMINISTRATOR,
            HousingPrincipals.HOUSING_MANAGER,
            HousingPrincipals.FINANCE_STAFF,
            HousingPrincipals.MAINTENANCE_STAFF,
            HousingPrincipals.STUDENT)) {
      for (Route route : staffRoutes(id)) {
        Response r = call(route.method(), route.path(), route.body(), caller.auth());
        assertThat(r.status()).as(caller.label() + " " + route).isEqualTo(403);
      }
    }
    assertThat(count("SELECT count(*) FROM intake")).isEqualTo(intakes);
    assertThat(asStaff(HttpMethod.GET, "/api/intakes/" + id, null).status()).isEqualTo(200);
  }

  @Test
  @Tag("AC-S2-F13-009-02")
  @Tag("BR-AUTH-04")
  void staffAreRefusedTheStudentListAndAStudentGetsIt() {
    for (Principal staff :
        List.of(
            HousingPrincipals.ACCOMMODATION_STAFF,
            HousingPrincipals.SYSTEM_ADMINISTRATOR,
            HousingPrincipals.HOUSING_MANAGER)) {
      assertThat(call(HttpMethod.GET, "/api/me/intakes", null, staff.auth()).status())
          .as(staff.label())
          .isEqualTo(403);
    }
    assertThat(asStudent(HttpMethod.GET, "/api/me/intakes", null).status()).isEqualTo(200);
  }

  @Test
  @Tag("AC-S2-F13-009-02")
  @Tag("BR-AUTH-04")
  void withoutASessionEveryRouteGives401() {
    UUID id = draftIntake(freshYear());
    for (Route route : staffRoutes(id)) {
      assertThat(call(route.method(), route.path(), route.body(), null).status())
          .as(route.toString())
          .isEqualTo(401);
    }
    assertThat(call(HttpMethod.GET, "/api/me/intakes", null, null).status()).isEqualTo(401);
  }

  @Test
  @Tag("AC-S2-F13-009-02")
  @Tag("BR-AUTH-04")
  void anUnsafeMethodWithoutCsrfIsRefused() throws Exception {
    long intakes = count("SELECT count(*) FROM intake");
    int status =
        mvc.perform(
                MockMvcRequestBuilders.post("/api/intakes")
                    .with(HousingPrincipals.ACCOMMODATION_STAFF.auth())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(draftJson(freshYear(), "Không CSRF", null)))
            .andReturn()
            .getResponse()
            .getStatus();

    assertThat(status).isEqualTo(403);
    assertThat(count("SELECT count(*) FROM intake")).isEqualTo(intakes);
  }
}
