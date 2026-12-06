package vn.edu.hust.dmhust.modules.notification.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.notification.support.NotificationIT;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * S2-F17 T044: every wave-1 endpoint as each role and anonymous. Endpoints waiting for C's
 * finance.contract (debt report and CSV) join when they exist.
 */
class NotificationAuthorizationIT extends NotificationIT {

  @Test
  @Tag("AC-S2-F17-010-01")
  void onlyTheGrantedRoleUsesEachEndpoint() throws Exception {
    Map<String, Session> callers = new LinkedHashMap<>();
    callers.put("STUDENT", fx.approved("authz-student"));
    for (RoleCode role :
        new RoleCode[] {
          RoleCode.ACCOMMODATION_STAFF,
          RoleCode.FINANCE_STAFF,
          RoleCode.HOUSING_MANAGER,
          RoleCode.MAINTENANCE_STAFF,
          RoleCode.SYSTEM_ADMINISTRATOR
        }) {
      callers.put(role.name(), fx.staff(role));
    }
    Map<String, String> grantedTo = new LinkedHashMap<>();
    grantedTo.put("/api/me/notices", "STUDENT");
    grantedTo.put("/api/audit-history?domain=FINANCE", "FINANCE_STAFF");
    grantedTo.put("/api/audit-history?domain=ACCOMMODATION", "ACCOMMODATION_STAFF");

    for (Map.Entry<String, String> endpoint : grantedTo.entrySet()) {
      for (Map.Entry<String, Session> caller : callers.entrySet()) {
        int expected = caller.getKey().equals(endpoint.getValue()) ? 200 : 403;
        assertThat(get(endpoint.getKey(), caller.getValue()).getStatus())
            .as("%s as %s", endpoint.getKey(), caller.getKey())
            .isEqualTo(expected);
      }
      assertThat(
              mvc.perform(MockMvcRequestBuilders.get(endpoint.getKey()))
                  .andReturn()
                  .getResponse()
                  .getStatus())
          .as("%s anonymous", endpoint.getKey())
          .isEqualTo(401);
    }
  }
}
