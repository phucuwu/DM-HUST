package vn.edu.hust.dmhust.platform.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals.Principal;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * S3-F21: the HTTP tests the API test-coverage baseline (specs/021-s3-documentation/
 * api-coverage-baseline.md) found missing. Each asserts behavior the operation already has.
 */
@AutoConfigureMockMvc
class ApiCoverageGapsIT extends PostgresIT {

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;

  @BeforeEach
  void accounts() {
    HousingPrincipals.ensureAccounts(jdbc);
  }

  private MockHttpServletResponse call(MockHttpServletRequestBuilder request, Principal who)
      throws Exception {
    request.with(csrf());
    if (who != null) {
      request.with(who.auth());
    }
    return mvc.perform(request).andReturn().getResponse();
  }

  private void assertError(MockHttpServletResponse response, int status, String code)
      throws Exception {
    assertThat(response.getStatus()).isEqualTo(status);
    JsonNode body = json.readTree(response.getContentAsString());
    assertThat(body.at("/error/code").asText()).isEqualTo(code);
  }

  @Test
  @Tag("AC-S3-F21-002-02")
  void staffAreRefusedTheStudentOnlyOwnRoutes() throws Exception {
    String id = UUID.randomUUID().toString();
    for (Principal staff :
        List.of(HousingPrincipals.ACCOMMODATION_STAFF, HousingPrincipals.SYSTEM_ADMINISTRATOR)) {
      List<MockHttpServletRequestBuilder> routes =
          List.of(
              request(HttpMethod.POST, "/api/me/cancellation-requests/" + id + "/withdraw")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{}"),
              request(HttpMethod.GET, "/api/me/home"),
              request(HttpMethod.GET, "/api/me/profile/evidence-files"),
              request(HttpMethod.POST, "/api/me/profile/evidence-files/disability-1/remove"),
              request(HttpMethod.GET, "/api/me/room-assignments/" + id),
              request(HttpMethod.GET, "/api/me/student-profile/correction-requests"),
              request(HttpMethod.GET, "/api/me/student-profile/history"));
      for (MockHttpServletRequestBuilder route : routes) {
        assertError(call(route, staff), 403, "FORBIDDEN");
      }
    }
  }

  @Test
  @Tag("AC-S3-F21-002-02")
  void onlyTheSystemAdministratorEditsAStudentRecord() throws Exception {
    String id = UUID.randomUUID().toString();
    for (Principal caller : List.of(HousingPrincipals.STUDENT, HousingPrincipals.HOUSING_MANAGER)) {
      assertError(
          call(
              request(HttpMethod.PATCH, "/api/students/" + id)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"version\":0}"),
              caller),
          403,
          "FORBIDDEN");
    }
  }

  @Test
  @Tag("AC-S3-F21-002-03")
  void anOutOfRangePageOrUnknownFilterIs400() throws Exception {
    Principal admin = HousingPrincipals.SYSTEM_ADMINISTRATOR;
    Principal student = HousingPrincipals.STUDENT;
    assertError(
        call(request(HttpMethod.GET, "/api/correction-requests?status=NOPE"), admin),
        400,
        "VALIDATION_FAILED");
    assertError(
        call(request(HttpMethod.GET, "/api/correction-requests?page=-1"), admin),
        400,
        "VALIDATION_FAILED");
    assertError(
        call(request(HttpMethod.GET, "/api/staff-accounts?role=NOPE"), admin),
        400,
        "VALIDATION_FAILED");
    assertError(
        call(request(HttpMethod.GET, "/api/me/applications?size=1000"), student),
        400,
        "VALIDATION_FAILED");
    assertError(
        call(request(HttpMethod.GET, "/api/me/notices?size=1000"), student),
        400,
        "VALIDATION_FAILED");
  }

  @Test
  @Tag("AC-S3-F21-002-03")
  void aBlankOrTooLongBuildingFilterIs400() throws Exception {
    Principal manager = HousingPrincipals.HOUSING_MANAGER;
    for (String path : List.of("/api/occupancy/capacity-history", "/api/occupancy/rent-history")) {
      assertError(
          call(request(HttpMethod.GET, path + "?building="), manager), 400, "VALIDATION_FAILED");
      assertError(
          call(request(HttpMethod.GET, path + "?building=" + "x".repeat(300)), manager),
          400,
          "VALIDATION_FAILED");
    }
  }
}
