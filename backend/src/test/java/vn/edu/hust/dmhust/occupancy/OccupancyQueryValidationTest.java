package vn.edu.hust.dmhust.occupancy;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.edu.hust.dmhust.modules.identity.application.authorization.RolePermissions;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.occupancy.api.OccupancyController;
import vn.edu.hust.dmhust.modules.occupancy.api.RoomHistoryController;
import vn.edu.hust.dmhust.modules.occupancy.application.DashboardAccess;
import vn.edu.hust.dmhust.modules.occupancy.application.dashboard.query.ReadDashboardHandler;
import vn.edu.hust.dmhust.modules.occupancy.application.history.query.ReadRoomHistoryHandler;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;
import vn.edu.hust.dmhust.platform.web.GlobalExceptionHandler;

class OccupancyQueryValidationTest {
  private static final UUID ACCOUNT = UUID.fromString("00000000-0000-4000-8000-000000000001");

  private MockMvc mvc() {
    IdentityQueries identity =
        () ->
            Optional.of(
                new CurrentAccount(
                    ACCOUNT,
                    ACCOUNT,
                    Classification.STAFF,
                    Set.of(RoleCode.HOUSING_MANAGER),
                    false));
    SecurityContextHolder.getContext()
        .setAuthentication(new TestingAuthenticationToken(ACCOUNT, null, "SIGNED_IN"));
    var access = new DashboardAccess(new RolePermissions(identity), identity);
    Clock clock = Clock.systemUTC();
    var dashboard =
        new ReadDashboardHandler(access, Optional.empty(), clock, new BusinessCalendar(clock));
    var history = new ReadRoomHistoryHandler(access, Optional.empty());
    return MockMvcBuilders.standaloneSetup(
            new OccupancyController(dashboard, access), new RoomHistoryController(history, access))
        .setControllerAdvice(new GlobalExceptionHandler())
        .build();
  }

  @AfterEach
  void clear() {
    SecurityContextHolder.clearContext();
  }

  @Test
  @Tag("AC-S1-F05-001-01")
  void blankOrOversizedBuildingIsRejectedWithValidationFailed() throws Exception {
    MockMvc mvc = mvc();
    for (String path :
        List.of(
            "/api/occupancy", "/api/occupancy/rent-history", "/api/occupancy/capacity-history")) {
      mvc.perform(get(path).param("building", "   "))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
          .andExpect(jsonPath("$.error.details[0].field").value("building"))
          .andExpect(jsonPath("$.error.details[0].code").value("NOT_BLANK"));
      mvc.perform(get(path).param("building", "B".repeat(21)))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
          .andExpect(jsonPath("$.error.details[0].field").value("building"))
          .andExpect(jsonPath("$.error.details[0].code").value("SIZE"));
    }
  }

  @Test
  @Tag("AC-S1-F05-001-01")
  void nonCanonicalOrUnknownRoomStatusIsRejectedWithValidationFailed() throws Exception {
    MockMvc mvc = mvc();
    for (String invalid : List.of("", "Available", "UnderMaintenance", "BOGUS")) {
      mvc.perform(get("/api/occupancy").param("roomStatus", invalid))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
          .andExpect(jsonPath("$.error.details[0].field").value("roomStatus"))
          .andExpect(jsonPath("$.error.details[0].code").value("INVALID_VALUE"));
    }
    for (String valid : List.of("AVAILABLE", "UNDER_MAINTENANCE", "INACTIVE")) {
      mvc.perform(get("/api/occupancy").param("roomStatus", valid))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.data.source").value("UNAVAILABLE"));
    }
  }
}
