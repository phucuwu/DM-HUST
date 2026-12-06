package vn.edu.hust.dmhust.modules.notification.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.notification.support.AuditRows;
import vn.edu.hust.dmhust.modules.notification.support.NotificationIT;
import vn.edu.hust.dmhust.modules.notification.support.NotificationTestConfig;
import vn.edu.hust.dmhust.platform.audit.AuditQuery;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * S2-F17 T040, quickstart wave 1 scenario 14, with D's scope check as a test-scope double. AC
 * 008-04 stays blocked until 2.04's rule is settled (OPEN-11); its APPLICATION half is NOT RUN.
 */
class AuditHistoryScopeIT extends NotificationIT {

  @Autowired private AuditRecorder recorder;
  @Autowired private AuditQuery query;
  @Autowired private PlatformTransactionManager transactions;

  @Test
  @Tag("AC-S2-F17-008-04")
  void accommodationStaffSeeOnlyEntriesTheScopeCheckAccepts() throws Exception {
    AuditRows rows = new AuditRows(recorder, query, new TransactionTemplate(transactions));
    Session staff = fx.staff(RoleCode.ACCOMMODATION_STAFF);
    String ref = "ASG-" + UUID.randomUUID();
    UUID inScope = rows.write("RESIDENCY", "ROOM_ALLOCATED", "ASSIGNMENT", ref, Map.of(), null);
    for (int i = 0; i < 30; i++) {
      rows.write("RESIDENCY", "ROOM_TRANSFERRED", "ASSIGNMENT", ref, Map.of(), null);
    }
    rows.write("FINANCE", "INVOICE_ISSUED", "ASSIGNMENT", ref, Map.of(), null);
    rows.write("APPLICATION", "APPLICATION_APPROVED", "ASSIGNMENT", ref, Map.of(), null);
    NotificationTestConfig.RESIDENCY_IN_SCOPE.add(staff.accountId() + ":" + inScope);

    JsonNode page =
        data(get("/api/audit-history?domain=ACCOMMODATION&recordRef=" + ref + "&size=10", staff));

    assertThat(page.get("items")).hasSize(1);
    assertThat(page.get("items").get(0).get("id").asText()).isEqualTo(inScope.toString());
    assertThat(get("/api/audit-history?domain=FINANCE&recordRef=" + ref, staff).getStatus())
        .isEqualTo(403);
  }
}
