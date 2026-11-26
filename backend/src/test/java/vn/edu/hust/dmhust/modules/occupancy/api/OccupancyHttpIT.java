package vn.edu.hust.dmhust.modules.occupancy.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.modules.occupancy.OccupancyTestDatabase;
import vn.edu.hust.dmhust.support.TestSessions;

@SpringBootTest(properties = {"dms.occupancy.synthetic=true", "dms.docs.public=true"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OccupancyHttpIT {
  @Autowired MockMvc mvc;
  @Autowired tools.jackson.databind.ObjectMapper json;
  @Autowired JdbcTemplate jdbc;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry r) {
    var ds = OccupancyTestDatabase.DATA;
    r.add("DB_URL", ds::getUrl);
    r.add("DB_USERNAME", ds::getUsername);
    r.add("DB_PASSWORD", ds::getPassword);
  }

  @Test
  void documentsTheReadOnlyOperation() throws Exception {
    mvc.perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.paths['/api/occupancy'].get.operationId").value("readOccupancy"))
        .andExpect(jsonPath("$.paths['/api/occupancy'].get.responses.length()").value(4))
        .andExpect(jsonPath("$.paths['/api/occupancy'].get.responses['200']").exists())
        .andExpect(jsonPath("$.paths['/api/occupancy'].get.responses['401']").exists())
        .andExpect(jsonPath("$.paths['/api/occupancy'].get.responses['403']").exists())
        .andExpect(jsonPath("$.paths['/api/occupancy'].post").doesNotExist());
  }

  @BeforeAll
  static void fixture() {
    OccupancyTestDatabase.loadFixture();
  }

  @Test
  @Tag("AC-S1-F05-001-01")
  @Tag("AC-S1-F05-002-05")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  @Tag("BR-RM-40")
  @Tag("BR-RM-52")
  @Tag("BR-RM-56")
  void signedInStaffUseOnlyTheirCurrentBuildingGrants() throws Exception {
    var sessions = new TestSessions(jdbc, signIn, codec);
    var staff = sessions.staff("occ-local", RoleCode.ACCOMMODATION_STAFF);
    var manager = sessions.staff("occ-campus", RoleCode.HOUSING_MANAGER);
    var finance = sessions.staff("occ-fin", RoleCode.FINANCE_STAFF);
    mvc.perform(get("/api/occupancy")).andExpect(status().isUnauthorized());
    mvc.perform(get("/api/occupancy").cookie(finance.cookie())).andExpect(status().isForbidden());
    mvc.perform(get("/api/occupancy").cookie(staff.cookie()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.buildings").isEmpty());
    jdbc.update("insert into occupancy_demo.staff_building values (?, 'A')", staff.accountId());
    mvc.perform(get("/api/occupancy").cookie(staff.cookie()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.source").value("SYNTHETIC_DEV_ONLY"))
        .andExpect(jsonPath("$.data.buildings.length()").value(1))
        .andExpect(jsonPath("$.data.buildings[0].building").value("A"));
    mvc.perform(get("/api/occupancy").cookie(staff.cookie()).param("building", "B"))
        .andExpect(jsonPath("$.data.rooms").isEmpty())
        .andExpect(jsonPath("$.data.buildings").isEmpty());
    mvc.perform(get("/api/occupancy").cookie(manager.cookie()))
        .andExpect(status().isOk())
        .andExpect(header().string("Cache-Control", "no-store"))
        .andExpect(jsonPath("$.data.buildings.length()").value(2));
    mvc.perform(get("/api/occupancy").cookie(manager.cookie()).param("roomStatus", "INVALID"))
        .andExpect(status().isBadRequest());
    mvc.perform(get("/api/occupancy").cookie(manager.cookie()).param("roomStatus", "Available"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.rooms[0].roomId").value(org.hamcrest.Matchers.nullValue()))
        .andExpect(jsonPath("$.data.rooms[0].roomStatus").value("Available"));
    jdbc.update("delete from occupancy_demo.staff_building where account_id=?", staff.accountId());
    mvc.perform(get("/api/occupancy").cookie(staff.cookie()))
        .andExpect(jsonPath("$.data.rooms").isEmpty());
  }

  @Test
  @Tag("AC-S1-F05-002-02")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void rentHistoryIncludesApplicableRatesAndPendingSchedulesOnlyWithinScope() throws Exception {
    verifyHistory(
        "rent-history", "monthlyRentVnd", java.util.List.of(300000, 350000, 250000, 280000));
  }

  @Test
  @Tag("AC-S1-F05-002-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void capacityHistoryReturnsAllAssociatedVersionsOnlyWithinScope() throws Exception {
    verifyHistory("capacity-history", "beds", java.util.List.of(3, 4));
  }

  private void verifyHistory(String operation, String value, java.util.List<Integer> expected101)
      throws Exception {
    String url = "/api/occupancy/" + operation;
    var sessions = new TestSessions(jdbc, signIn, codec);
    var manager = sessions.staff("hist-manager", RoleCode.HOUSING_MANAGER);
    var staff = sessions.staff("hist-staff", RoleCode.ACCOMMODATION_STAFF, RoleCode.FINANCE_STAFF);
    var finance = sessions.staff("hist-fin", RoleCode.FINANCE_STAFF);
    mvc.perform(get(url)).andExpect(status().isUnauthorized());
    mvc.perform(get(url).cookie(finance.cookie())).andExpect(status().isForbidden());
    mvc.perform(get(url).cookie(manager.cookie()).param("building", "B"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.entries[0].building").value("B"));
    mvc.perform(get(url).cookie(staff.cookie()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.entries").isEmpty());
    jdbc.update("insert into occupancy_demo.staff_building values (?, 'A')", staff.accountId());
    var response =
        mvc.perform(get(url).cookie(staff.cookie()))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse();
    var values = new java.util.ArrayList<Integer>();
    for (var entry : json.readTree(response.getContentAsByteArray()).at("/data/entries")) {
      org.assertj.core.api.Assertions.assertThat(entry.required("building").asText())
          .isEqualTo("A");
      if (entry.required("roomNumber").asText().equals("101")) {
        values.add(entry.required(value).intValue());
      }
    }
    org.assertj.core.api.Assertions.assertThat(values).containsExactlyElementsOf(expected101);
    for (String filter : java.util.List.of("B", "missing"))
      mvc.perform(get(url).cookie(staff.cookie()).param("building", filter))
          .andExpect(jsonPath("$.data.entries").isEmpty());
    mvc.perform(get("/api/occupancy").cookie(manager.cookie()).param("roomStatus", "INVALID"))
        .andExpect(status().isBadRequest());
    mvc.perform(get("/api/occupancy").cookie(manager.cookie()).param("roomStatus", "Available"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.rooms[0].roomId").value(org.hamcrest.Matchers.nullValue()))
        .andExpect(jsonPath("$.data.rooms[0].roomStatus").value("Available"));
    jdbc.update("delete from occupancy_demo.staff_building where account_id=?", staff.accountId());
    mvc.perform(get(url).cookie(staff.cookie())).andExpect(jsonPath("$.data.entries").isEmpty());
  }
}
