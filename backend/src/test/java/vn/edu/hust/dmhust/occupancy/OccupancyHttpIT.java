package vn.edu.hust.dmhust.occupancy;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.hust.dmhust.modules.identity.application.SignIn;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.TestSessions;

@SpringBootTest(properties = {"dms.occupancy.synthetic=true", "dms.docs.public=true"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OccupancyHttpIT {
  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired SignIn signIn;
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
        .andExpect(jsonPath("$.paths['/api/occupancy'].get.responses.length()").value(3))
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
    jdbc.update("delete from occupancy_demo.staff_building where account_id=?", staff.accountId());
    mvc.perform(get("/api/occupancy").cookie(staff.cookie()))
        .andExpect(jsonPath("$.data.rooms").isEmpty());
  }
}
