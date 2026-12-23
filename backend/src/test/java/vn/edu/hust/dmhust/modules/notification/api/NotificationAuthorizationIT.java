package vn.edu.hust.dmhust.modules.notification.api;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.edu.hust.dmhust.modules.notification.support.NotificationTestConfig.BALANCES;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.notification.support.NotificationIT;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * S2-F17 T044: every wave-1 endpoint as each role and anonymously. Only the granted role gets
 * through; every other signed-in caller is refused with 403, an anonymous one with 401, and a
 * student naming a notice that is not theirs gets 404, the answer for a missing notice.
 */
class NotificationAuthorizationIT extends NotificationIT {

  private static final String REFERENCE = "2026-11-01T00:00:00Z";

  private interface Call {
    MockHttpServletResponse as(Session session) throws Exception;
  }

  @Test
  @Tag("AC-S2-F17-010-01")
  void onlyTheGrantedRoleUsesEachWaveOneEndpoint() throws Exception {
    BALANCES.reset();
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
    String someoneElsesNotice = "/api/me/notices/" + UUID.randomUUID();
    String report = "/api/finance/debt-report?reference=" + REFERENCE;
    JsonNode viewed = data(get(report, callers.get("FINANCE_STAFF")));
    String csv =
        "/api/finance/debt-report.csv?reference="
            + REFERENCE
            + "&fingerprint="
            + viewed.get("resultFingerprint").asText();

    expect("GET /api/me/notices", s -> get("/api/me/notices", s), callers, "STUDENT", 200);
    expect("POST read", s -> post(someoneElsesNotice + "/read", s, null), callers, "STUDENT", 404);
    expect("POST open", s -> post(someoneElsesNotice + "/open", s, null), callers, "STUDENT", 404);
    expect(
        "GET financial audit history",
        s -> get("/api/audit-history?domain=FINANCE", s),
        callers,
        "FINANCE_STAFF",
        200);
    expect(
        "GET accommodation audit history",
        s -> get("/api/audit-history?domain=ACCOMMODATION", s),
        callers,
        "ACCOMMODATION_STAFF",
        200);
    expect("GET debt report", s -> get(report, s), callers, "FINANCE_STAFF", 200);
    expect("GET debt report CSV", s -> get(csv, s), callers, "FINANCE_STAFF", 200);

    for (String anonymous :
        new String[] {
          "/api/me/notices",
          "/api/audit-history?domain=FINANCE",
          "/api/audit-history?domain=ACCOMMODATION",
          report,
          csv
        }) {
      assertThat(
              mvc.perform(MockMvcRequestBuilders.get(anonymous))
                  .andReturn()
                  .getResponse()
                  .getStatus())
          .as("GET %s anonymous", anonymous)
          .isEqualTo(401);
    }
    for (String action : new String[] {"/read", "/open"}) {
      assertThat(
              mvc.perform(MockMvcRequestBuilders.post(someoneElsesNotice + action))
                  .andReturn()
                  .getResponse()
                  .getStatus())
          .as("POST %s anonymous", action)
          .isIn(401, 403);
    }
  }

  @Test
  @Tag("AC-S2-F17-010-01")
  void onlyTheGrantedRoleUsesEachWaveTwoEndpoint() throws Exception {
    Map<String, Session> callers = new LinkedHashMap<>();
    callers.put("STUDENT", fx.approved("authz2-student"));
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
    String preference = "/api/me/notification-preference";

    expect("GET preference", s -> get(preference, s), callers, "STUDENT", 200);
    expect(
        "PUT preference",
        s -> put(preference, s, Map.of("businessEmails", true)),
        callers,
        "STUDENT",
        200);
    expect(
        "GET finance failure queue",
        s -> get("/api/notice-failures?team=FINANCE", s),
        callers,
        "FINANCE_STAFF",
        200);
    expect(
        "GET accommodation failure queue",
        s -> get("/api/notice-failures?team=ACCOMMODATION", s),
        callers,
        "ACCOMMODATION_STAFF",
        200);

    for (String anonymous :
        new String[] {
          preference, "/api/notice-failures?team=FINANCE", "/api/notice-failures?team=ACCOMMODATION"
        }) {
      assertThat(
              mvc.perform(MockMvcRequestBuilders.get(anonymous))
                  .andReturn()
                  .getResponse()
                  .getStatus())
          .as("GET %s anonymous", anonymous)
          .isEqualTo(401);
    }
    assertThat(
            mvc.perform(
                    MockMvcRequestBuilders.post(
                        "/api/notice-failures/" + UUID.randomUUID() + "/retry"))
                .andReturn()
                .getResponse()
                .getStatus())
        .as("POST retry anonymous")
        .isIn(401, 403);
  }

  private static void expect(
      String endpoint, Call call, Map<String, Session> callers, String granted, int grantedStatus)
      throws Exception {
    for (Map.Entry<String, Session> caller : callers.entrySet()) {
      MockHttpServletResponse response = call.as(caller.getValue());
      int expected = caller.getKey().equals(granted) ? grantedStatus : 403;
      assertThat(response.getStatus())
          .as("%s as %s: %s", endpoint, caller.getKey(), response.getContentAsString())
          .isEqualTo(expected);
    }
  }
}
