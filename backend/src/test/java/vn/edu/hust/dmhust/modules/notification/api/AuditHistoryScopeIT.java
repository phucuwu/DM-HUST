package vn.edu.hust.dmhust.modules.notification.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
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

  private AuditRows rows;

  @BeforeEach
  void rows() {
    rows = new AuditRows(recorder, query, new TransactionTemplate(transactions));
  }

  @Test
  @Tag("AC-S2-F17-008-04")
  void accommodationStaffSeeOnlyEntriesTheScopeCheckAccepts() throws Exception {
    Session staff = fx.staff(RoleCode.ACCOMMODATION_STAFF);
    String ref = "ASG-" + UUID.randomUUID();
    UUID inScope = rows.write("RESIDENCY", "ROOM_ALLOCATED", "ASSIGNMENT", ref, Map.of(), null);
    rows.writeMany("RESIDENCY", "ROOM_TRANSFERRED", "ASSIGNMENT", ref, 30);
    rows.write("FINANCE", "INVOICE_ISSUED", "ASSIGNMENT", ref, Map.of(), null);
    rows.write("APPLICATION", "APPLICATION_APPROVED", "ASSIGNMENT", ref, Map.of(), null);
    allow(staff, inScope);

    JsonNode page =
        data(get("/api/audit-history?domain=ACCOMMODATION&recordRef=" + ref + "&size=10", staff));

    assertThat(page.get("items")).hasSize(1);
    assertThat(page.get("items").get(0).get("id").asText()).isEqualTo(inScope.toString());
    assertThat(page.get("nextCursor").isNull()).isTrue();
    assertThat(get("/api/audit-history?domain=FINANCE&recordRef=" + ref, staff).getStatus())
        .isEqualTo(403);
  }

  /**
   * Codex review of PR #60 (P2): a page that filled before its rounds were used up made the next
   * page start at {@code page * 5} underlying pages, so 60 in-scope entries at size 10 gave 51 to
   * 60 as page 1. Following the cursor must return every in-scope entry once, in order.
   */
  @Test
  @Tag("AC-S2-F17-008-04")
  void followingTheCursorReturnsEveryInScopeEntryOnceInOrder() throws Exception {
    Session staff = fx.staff(RoleCode.ACCOMMODATION_STAFF);
    String ref = "ASG-" + UUID.randomUUID();
    rows.writeMany("RESIDENCY", "ROOM_TRANSFERRED", "ASSIGNMENT", ref, 130);
    List<UUID> all = rows.ids(Set.of("RESIDENCY"), "ASSIGNMENT", ref);
    List<UUID> expected = new ArrayList<>();
    for (int i = 0; i < all.size(); i++) {
      // the 60 newest are all in scope; past them, one in seven, across a chunk boundary
      if (i < 60 || i % 7 == 0) {
        expected.add(all.get(i));
        allow(staff, all.get(i));
      }
    }

    List<UUID> seen = walk(staff, ref, 10);

    assertThat(seen).containsExactlyElementsOf(expected);
  }

  @Test
  @Tag("AC-S2-F17-008-04")
  void aPageStopsAfterFiveChunksAndTheCursorGoesOnFromThere() throws Exception {
    Session staff = fx.staff(RoleCode.ACCOMMODATION_STAFF);
    String ref = "ASG-" + UUID.randomUUID();
    UUID oldest = rows.write("RESIDENCY", "ROOM_ALLOCATED", "ASSIGNMENT", ref, Map.of(), null);
    rows.writeMany("RESIDENCY", "ROOM_TRANSFERRED", "ASSIGNMENT", ref, 500);
    allow(staff, oldest);

    JsonNode first =
        data(get("/api/audit-history?domain=ACCOMMODATION&recordRef=" + ref + "&size=10", staff));
    JsonNode second =
        data(
            get(
                "/api/audit-history?domain=ACCOMMODATION&recordRef="
                    + ref
                    + "&size=10&cursor="
                    + first.get("nextCursor").asText(),
                staff));

    assertThat(first.get("items")).isEmpty();
    assertThat(first.get("hasMore").asBoolean()).isTrue();
    assertThat(second.get("items")).hasSize(1);
    assertThat(second.get("items").get(0).get("id").asText()).isEqualTo(oldest.toString());
    assertThat(second.get("nextCursor").isNull()).isTrue();
  }

  /**
   * Codex review of PR #60 (P2): {@code correctedBy} and {@code correctsId} named entries without
   * asking the scope check, revealing that an out-of-scope entry exists.
   */
  @Test
  @Tag("AC-S2-F17-008-04")
  void linksNameOnlyEntriesTheScopeCheckAccepts() throws Exception {
    Session staff = fx.staff(RoleCode.ACCOMMODATION_STAFF);
    String ref = "ASG-" + UUID.randomUUID();
    UUID shownOriginal =
        rows.write("RESIDENCY", "ROOM_ALLOCATED", "ASSIGNMENT", ref, Map.of(), null);
    rows.write("RESIDENCY", "ALLOCATION_CORRECTED", "ASSIGNMENT", ref, Map.of(), shownOriginal);
    UUID hiddenOriginal =
        rows.write("RESIDENCY", "ROOM_ALLOCATED", "ASSIGNMENT", ref, Map.of(), null);
    UUID shownCorrection =
        rows.write(
            "RESIDENCY", "ALLOCATION_CORRECTED", "ASSIGNMENT", ref, Map.of(), hiddenOriginal);
    UUID linkedOriginal =
        rows.write("RESIDENCY", "ROOM_ALLOCATED", "ASSIGNMENT", ref, Map.of(), null);
    UUID linkedCorrection =
        rows.write(
            "RESIDENCY", "ALLOCATION_CORRECTED", "ASSIGNMENT", ref, Map.of(), linkedOriginal);
    allow(staff, shownOriginal);
    allow(staff, shownCorrection);
    allow(staff, linkedOriginal);
    allow(staff, linkedCorrection);

    JsonNode items =
        data(get("/api/audit-history?domain=ACCOMMODATION&recordRef=" + ref, staff)).get("items");

    assertThat(items).hasSize(4);
    assertThat(byId(items, shownOriginal).get("correctedBy")).isEmpty();
    assertThat(byId(items, shownCorrection).get("correctsId").isNull()).isTrue();
    assertThat(byId(items, linkedOriginal).get("correctedBy").get(0).asText())
        .isEqualTo(linkedCorrection.toString());
    assertThat(byId(items, linkedCorrection).get("correctsId").asText())
        .isEqualTo(linkedOriginal.toString());
  }

  private List<UUID> walk(Session staff, String ref, int size) throws Exception {
    List<UUID> seen = new ArrayList<>();
    String cursor = null;
    do {
      JsonNode page =
          data(
              get(
                  "/api/audit-history?domain=ACCOMMODATION&recordRef="
                      + ref
                      + "&size="
                      + size
                      + (cursor == null ? "" : "&cursor=" + cursor),
                  staff));
      page.get("items").forEach(i -> seen.add(UUID.fromString(i.get("id").asText())));
      cursor = page.get("nextCursor").isNull() ? null : page.get("nextCursor").asText();
    } while (cursor != null);
    return seen;
  }

  private static JsonNode byId(JsonNode items, UUID id) {
    for (JsonNode item : items) {
      if (item.get("id").asText().equals(id.toString())) {
        return item;
      }
    }
    throw new AssertionError("no item " + id);
  }

  private static void allow(Session staff, UUID entry) {
    NotificationTestConfig.RESIDENCY_IN_SCOPE.add(staff.accountId() + ":" + entry);
  }
}
