package vn.edu.hust.dmhust.occupancy;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Clock;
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
import vn.edu.hust.dmhust.modules.identity.contract.*;
import vn.edu.hust.dmhust.modules.occupancy.api.OccupancyController;
import vn.edu.hust.dmhust.modules.occupancy.application.*;
import vn.edu.hust.dmhust.modules.occupancy.application.dashboard.query.ReadDashboardHandler;
import vn.edu.hust.dmhust.modules.occupancy.application.port.read.*;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;
import vn.edu.hust.dmhust.platform.web.GlobalExceptionHandler;

class DashboardDenialIT {
  static final UUID ACCOUNT = UUID.fromString("00000000-0000-4000-8000-000000000001");

  static MockMvc dashboard(Set<RoleCode> roles, Optional<OccupancySource> source) {
    IdentityQueries identity =
        () ->
            roles.isEmpty()
                ? Optional.empty()
                : Optional.of(
                    new CurrentAccount(
                        ACCOUNT,
                        ACCOUNT,
                        roles.contains(RoleCode.STUDENT)
                            ? Classification.STUDENT
                            : Classification.STAFF,
                        roles,
                        false));
    if (!roles.isEmpty()) {
      SecurityContextHolder.getContext()
          .setAuthentication(new TestingAuthenticationToken(ACCOUNT, null, "SIGNED_IN"));
    }
    Clock clock = Clock.systemUTC();
    var access = new DashboardAccess(new RolePermissions(identity), identity);
    var read = new ReadDashboardHandler(access, source, clock, new BusinessCalendar(clock));
    return MockMvcBuilders.standaloneSetup(new OccupancyController(read, access))
        .setControllerAdvice(new GlobalExceptionHandler())
        .build();
  }

  @AfterEach
  void clear() {
    SecurityContextHolder.clearContext();
  }

  @Test
  @Tag("AC-S1-F05-001-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void ungrantedRolesReceive403BeforeTheSourceIsRead() throws Exception {
    for (var role : ListOfDenied.ROLES) {
      OccupancySource trap =
          (at, id, campus, building, status) -> {
            throw new AssertionError("unauthorized source access");
          };
      dashboard(Set.of(role), Optional.of(trap))
          .perform(get("/api/occupancy"))
          .andExpect(status().isForbidden())
          .andExpect(jsonPath("$.error.code").value("FORBIDDEN"))
          .andExpect(jsonPath("$.data").doesNotExist());
    }
  }

  @Test
  void deniedCallerReceives403BeforeQueryValidation() throws Exception {
    dashboard(Set.of(RoleCode.FINANCE_STAFF), Optional.empty())
        .perform(get("/api/occupancy").param("roomStatus", "BAD").param("building", " "))
        .andExpect(status().isForbidden());
  }

  private static class ListOfDenied {
    static final Set<RoleCode> ROLES =
        Set.of(
            RoleCode.FINANCE_STAFF,
            RoleCode.MAINTENANCE_STAFF,
            RoleCode.SYSTEM_ADMINISTRATOR,
            RoleCode.STUDENT);
  }
}
