package vn.edu.hust.dmhust.modules.occupancy.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.occupancy.application.port.read.*;

class StaffReadScopeIT {
  @AfterEach
  void clear() {
    SecurityContextHolder.clearContext();
  }

  @Test
  @Tag("AC-S1-F05-002-05")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void trustedRoleDeterminesScopeAndForeignBuildingContributesNoTotals() throws Exception {
    for (boolean manager : List.of(false, true)) {
      OccupancyReadRepository source =
          new OccupancyReadRepository() {
            @Override
            public String source() {
              return "TEST";
            }

            @Override
            public List<RoomFactsRow> rooms(
                Instant reference, OccupancyScope scope, String building, String roomStatus) {
              assertThat(scope.accountId()).isEqualTo(DashboardDenialIT.ACCOUNT);
              assertThat(scope.campus()).isEqualTo(manager);
              assertThat(building).isEqualTo("B");
              return scope.campus()
                  ? List.of(
                      new RoomFactsRow(
                          null,
                          "B",
                          1,
                          "101",
                          "AVAILABLE",
                          "Single",
                          "ACTIVE",
                          1,
                          true,
                          true,
                          List.of()))
                  : List.of();
            }

            @Override
            public List<RentHistoryRow> rents(OccupancyScope scope, String building) {
              return List.of();
            }

            @Override
            public List<CapacityHistoryRow> capacities(OccupancyScope scope, String building) {
              return List.of();
            }
          };
      var roles =
          manager
              ? Set.of(RoleCode.HOUSING_MANAGER, RoleCode.ACCOMMODATION_STAFF)
              : Set.of(RoleCode.ACCOMMODATION_STAFF, RoleCode.FINANCE_STAFF);
      var result =
          DashboardDenialIT.dashboard(roles, Optional.of(source))
              .perform(get("/api/occupancy").param("building", "B"))
              .andExpect(status().isOk());
      result
          .andExpect(jsonPath("$.data.rooms.length()").value(manager ? 1 : 0))
          .andExpect(jsonPath("$.data.buildings.length()").value(manager ? 1 : 0));
    }
  }

  @Test
  @Tag("AC-S1-F05-002-05")
  @Tag("BR-AUTH-04")
  void anonymousHasNoReport() throws Exception {
    DashboardDenialIT.dashboard(Set.of(), Optional.empty())
        .perform(get("/api/occupancy"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.data").doesNotExist());
  }

  @Test
  @Tag("AC-S1-F05-001-09")
  @Tag("BR-RM-40")
  @Tag("BR-RM-56")
  void productionWithoutAReaderReturnsUnavailable() throws Exception {
    DashboardDenialIT.dashboard(Set.of(RoleCode.HOUSING_MANAGER), Optional.empty())
        .perform(get("/api/occupancy"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.source").value("UNAVAILABLE"))
        .andExpect(jsonPath("$.data.rooms").isEmpty())
        .andExpect(jsonPath("$.data.buildings").isEmpty());
  }
}
