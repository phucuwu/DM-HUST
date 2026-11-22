package vn.edu.hust.dmhust.modules.identity.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** The S1-F02 role matrix exercised through the delivered F03, F04 and F05 HTTP routes. */
class RoleAuthorizationWebIT extends StudentApiIT {

  @Test
  @Tag("AC-S1-F02-005-01")
  @Tag("AC-S1-F02-005-02")
  @Tag("BR-AUTH-04")
  void studentCanReadOwnProfileButCannotReadAnotherStudentOrStaffRoutes() throws Exception {
    Session own = fx.approved("role-own");
    Session other = fx.approved("role-other");
    assertThat(get("/api/me/student-profile", own).getStatus()).isEqualTo(200);
    var foreign = get("/api/students/" + other.accountId(), own);
    var missing = get("/api/students/00000000-0000-0000-0000-000000000001", own);
    assertThat(foreign.getStatus()).isEqualTo(403);
    assertThat(missing.getStatus()).isEqualTo(403);
    assertThat(foreign.getContentAsString()).isEqualTo(missing.getContentAsString());
    assertThat(foreign.getContentAsString()).doesNotContain(other.accountId().toString());
    assertThat(get("/api/occupancy", own).getStatus()).isEqualTo(403);
    assertThat(get("/api/students", own).getStatus()).isEqualTo(403);
  }

  @Test
  @Tag("AC-S1-F02-005-03")
  @Tag("AC-S1-F02-005-04")
  @Tag("AC-S1-F02-005-05")
  @Tag("AC-S1-F02-005-06")
  @Tag("BR-AUTH-49")
  @Tag("BR-AUTH-54")
  void staffAndAdministratorGrantsApplyToRealHousingAndDashboardRoutes() throws Exception {
    Session manager = fx.staff(RoleCode.HOUSING_MANAGER);
    Session accommodation = fx.staff(RoleCode.ACCOMMODATION_STAFF);
    Session both = fx.staff(RoleCode.HOUSING_MANAGER, RoleCode.ACCOMMODATION_STAFF);
    Session administrator = fx.staff(RoleCode.SYSTEM_ADMINISTRATOR);
    assertThat(get("/api/occupancy", manager).getStatus()).isEqualTo(200);
    assertThat(get("/api/occupancy", accommodation).getStatus()).isEqualTo(200);
    assertThat(get("/api/occupancy", both).getStatus()).isEqualTo(200);
    assertThat(get("/api/occupancy", administrator).getStatus()).isEqualTo(403);
    assertThat(get("/api/students", administrator).getStatus()).isEqualTo(200);
    var firstType =
        java.util.Map.of(
            "name",
            "Role test " + java.util.UUID.randomUUID(),
            "bedCapacity",
            2,
            "monthlyRent",
            1000000);
    var secondType =
        java.util.Map.of(
            "name",
            "Role test " + java.util.UUID.randomUUID(),
            "bedCapacity",
            2,
            "monthlyRent",
            1000000);
    assertThat(post("/api/room-types", manager, firstType).getStatus()).isEqualTo(201);
    assertThat(post("/api/room-types", accommodation, firstType).getStatus()).isEqualTo(403);
    assertThat(post("/api/room-types", both, secondType).getStatus()).isEqualTo(201);
    assertThat(post("/api/room-types", administrator, secondType).getStatus()).isEqualTo(403);
  }
}
