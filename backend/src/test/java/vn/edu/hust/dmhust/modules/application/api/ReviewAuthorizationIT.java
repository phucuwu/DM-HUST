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

/** S2-F13 T070 and T092: who may call the review, appeal and queue routes. */
class ReviewAuthorizationIT extends ApplicationWebIT {

  private record Route(HttpMethod method, String path, String body) {}

  private static List<Route> staffRoutes(UUID application, UUID appeal) {
    return List.of(
        new Route(HttpMethod.GET, "/api/applications", null),
        new Route(HttpMethod.GET, "/api/applications/" + application, null),
        new Route(
            HttpMethod.POST,
            "/api/applications/" + application + "/approve",
            "{\"revision\":1,\"disabilityPoint\":0,\"hardshipPoint\":0}"),
        new Route(
            HttpMethod.POST,
            "/api/applications/" + application + "/reject",
            "{\"revision\":1,\"reason\":\"Thiếu\"}"),
        new Route(HttpMethod.GET, "/api/appeals", null),
        new Route(HttpMethod.GET, "/api/allocation-queue", null),
        new Route(
            HttpMethod.POST,
            "/api/appeals/" + appeal + "/uphold",
            "{\"disabilityPoint\":0,\"hardshipPoint\":0}"),
        new Route(
            HttpMethod.POST,
            "/api/appeals/" + appeal + "/dismiss",
            "{\"decisionNote\":\"Không\"}"));
  }

  @Test
  @Tag("AC-S2-F13-009-01")
  @Tag("BR-AUTH-49")
  void aPersonWithSeveralRolesHasThePermissionsOfAllOfThem() {
    Principal both =
        new Principal(
            "managerAndAccommodationStaff",
            HousingPrincipals.ACCOMMODATION_STAFF.accountId(),
            List.of("HOUSING_MANAGER", "ACCOMMODATION_STAFF"));
    Principal without =
        new Principal(
            "adminAndHousingManager",
            HousingPrincipals.ADMIN_AND_HOUSING_MANAGER.accountId(),
            List.of("SYSTEM_ADMINISTRATOR", "HOUSING_MANAGER"));
    Response fresh = submitted(eligibleStudent(), openIntake());
    String approve = "/api/applications/" + fresh.id() + "/approve";
    String points = "{\"revision\":1,\"disabilityPoint\":0,\"hardshipPoint\":0}";

    for (String path :
        List.of("/api/intakes", "/api/applications", "/api/appeals", "/api/allocation-queue")) {
      assertThat(call(HttpMethod.GET, path, null, both.auth()).status()).as(path).isEqualTo(200);
      assertThat(call(HttpMethod.GET, path, null, without.auth()).status()).as(path).isEqualTo(403);
    }
    assertThat(call(HttpMethod.POST, approve, points, without.auth()).status()).isEqualTo(403);
    assertThat(call(HttpMethod.POST, approve, points, both.auth()).status()).isEqualTo(200);
  }

  @Test
  @Tag("AC-S2-F13-009-01")
  @Tag("AC-S2-F13-009-02")
  @Tag("BR-AUTH-04")
  void studentsAndOtherStaffRolesAreRefusedEveryStaffRoute() {
    Appealed a = appealed(openIntake());
    Response fresh = submitted(eligibleStudent(), openIntake());
    long reviews = count("SELECT count(*) FROM application_review");
    for (Principal caller :
        List.of(
            HousingPrincipals.STUDENT,
            HousingPrincipals.SYSTEM_ADMINISTRATOR,
            HousingPrincipals.HOUSING_MANAGER,
            HousingPrincipals.FINANCE_STAFF,
            HousingPrincipals.MAINTENANCE_STAFF)) {
      for (Route route : staffRoutes(fresh.id(), a.appeal())) {
        assertThat(call(route.method(), route.path(), route.body(), caller.auth()).status())
            .as(caller.label() + " " + route)
            .isEqualTo(403);
      }
    }
    for (Route route : staffRoutes(fresh.id(), a.appeal())) {
      assertThat(call(route.method(), route.path(), route.body(), a.student().auth()).status())
          .as("applicant " + route)
          .isEqualTo(403);
    }
    assertThat(count("SELECT count(*) FROM application_review")).isEqualTo(reviews);
    assertThat(scalar("SELECT status FROM application_appeal WHERE id = ?", a.appeal()))
        .isEqualTo("PENDING");
  }

  @Test
  @Tag("AC-S2-F13-009-02")
  void staffAreRefusedTheAppealRouteAndNoSessionGives401() {
    Student student = eligibleStudent();
    Response s = submitted(student, openIntake());
    reject(s.id(), 1, "Thiếu giấy tờ");

    assertThat(
            asStaff(
                    HttpMethod.POST,
                    "/api/me/applications/" + s.id() + "/appeals",
                    "{\"reason\":\"Tôi có giấy tờ\"}")
                .status())
        .isEqualTo(403);
    for (Route route : staffRoutes(s.id(), UUID.randomUUID())) {
      assertThat(call(route.method(), route.path(), route.body(), null).status())
          .as(route.toString())
          .isEqualTo(401);
    }
    assertThat(
            call(
                    HttpMethod.POST,
                    "/api/me/applications/" + s.id() + "/appeals",
                    "{\"reason\":\"Tôi\"}",
                    null)
                .status())
        .isEqualTo(401);
  }

  @Test
  @Tag("AC-S2-F13-009-02")
  void anUnsafeMethodWithoutCsrfIsRefused() throws Exception {
    Response s = submitted(eligibleStudent(), openIntake());
    int status =
        mvc.perform(
                MockMvcRequestBuilders.post("/api/applications/" + s.id() + "/approve")
                    .with(HousingPrincipals.ACCOMMODATION_STAFF.auth())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"revision\":1,\"disabilityPoint\":0,\"hardshipPoint\":0}"))
            .andReturn()
            .getResponse()
            .getStatus();

    assertThat(status).isEqualTo(403);
    assertThat(reviews(s.id())).isZero();
  }
}
