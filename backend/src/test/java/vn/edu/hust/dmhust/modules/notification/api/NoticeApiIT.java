package vn.edu.hust.dmhust.modules.notification.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.identity.contract.AccountLifecycle;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.notification.support.NotificationIT;
import vn.edu.hust.dmhust.modules.notification.support.NotificationTestConfig;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** S2-F17 T020, quickstart wave 1 scenario 7: the student's own inbox over HTTP. */
class NoticeApiIT extends NotificationIT {

  @Autowired private AccountLifecycle lifecycle;

  @Test
  @Tag("AC-S2-F17-002-01")
  void aStudentListsOnlyOwnNoticesNewestFirstWithTheUnreadCount() throws Exception {
    Session a = fx.approved("ntc-list-a");
    Session b = fx.approved("ntc-list-b");
    NotificationTestConfig.APPLICATIONS.publish(
        "APPLICATION_APPROVED", a.accountId(), "APPLICATION", "APP-A1");
    pollAll();
    NotificationTestConfig.RESIDENCY.publish(
        "ROOM_ALLOCATED", a.accountId(), "ASSIGNMENT", "ASG-A2");
    NotificationTestConfig.RESIDENCY.publish(
        "ROOM_ALLOCATED", b.accountId(), "ASSIGNMENT", "ASG-B1");
    pollAll();

    MockHttpServletResponse response = get("/api/me/notices", a);

    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    JsonNode data = data(response);
    assertThat(data.get("totalElements").asLong()).isEqualTo(2);
    assertThat(data.get("unreadCount").asLong()).isEqualTo(2);
    assertThat(data.get("items").get(0).get("recordRef").asText()).isEqualTo("ASG-A2");
    assertThat(data.get("items").get(1).get("recordRef").asText()).isEqualTo("APP-A1");
    assertThat(data.get("items").get(0).has("text")).isFalse();
  }

  @Test
  @Tag("AC-S2-F17-002-02")
  void markingReadIsIdempotentAndLowersTheUnreadCount() throws Exception {
    Session a = fx.approved("ntc-read");
    UUID id = noticeFor(a.accountId(), "APP-READ");

    assertThat(post("/api/me/notices/" + id + "/read", a, null).getStatus()).isEqualTo(204);
    assertThat(post("/api/me/notices/" + id + "/read", a, null).getStatus()).isEqualTo(204);

    JsonNode data = data(get("/api/me/notices", a));
    assertThat(data.get("unreadCount").asLong()).isZero();
    assertThat(data.get("items").get(0).get("read").asBoolean()).isTrue();
  }

  @Test
  @Tag("AC-S2-F17-002-03")
  void anotherStudentsNoticeIsAnsweredLikeAMissingOneAndStaffAreRefused() throws Exception {
    Session a = fx.approved("ntc-own-a");
    Session b = fx.approved("ntc-own-b");
    UUID id = noticeFor(a.accountId(), "APP-OWN");
    Session staff = fx.staff(RoleCode.HOUSING_MANAGER);

    MockHttpServletResponse byOther = post("/api/me/notices/" + id + "/read", b, null);
    MockHttpServletResponse missing =
        post("/api/me/notices/" + UUID.randomUUID() + "/read", b, null);
    assertThat(byOther.getStatus()).isEqualTo(404);
    assertThat(byOther.getContentAsString()).isEqualTo(missing.getContentAsString());
    assertThat(post("/api/me/notices/" + id + "/open", b, null).getStatus()).isEqualTo(404);
    assertThat(get("/api/me/notices", staff).getStatus()).isEqualTo(403);
    assertThat(post("/api/me/notices/" + id + "/open", staff, null).getStatus()).isEqualTo(403);
    assertThat(
            jdbc.queryForObject(
                "SELECT read_at IS NULL FROM notice WHERE id = ?", Boolean.class, id))
        .isTrue();
  }

  @Test
  @Tag("AC-S2-F17-002-04")
  void openingGivesOnlyTheLinkTargetAndADeactivatedAccountIsSignedOut() throws Exception {
    Session a = fx.approved("ntc-open");
    UUID id = noticeFor(a.accountId(), "APP-OPEN");

    MockHttpServletResponse opened = post("/api/me/notices/" + id + "/open", a, null);

    assertThat(opened.getStatus()).as(opened.getContentAsString()).isEqualTo(200);
    JsonNode target = data(opened);
    assertThat(target.get("recordType").asText()).isEqualTo("APPLICATION");
    assertThat(target.get("recordRef").asText()).isEqualTo("APP-OPEN");
    assertThat(target.size()).isEqualTo(2);
    assertThat(data(get("/api/me/notices", a)).get("unreadCount").asLong()).isZero();

    lifecycle.deactivate(fx.administrator().accountId(), a.accountId(), "Synthetic test reason");

    assertThat(post("/api/me/notices/" + id + "/open", a, null).getStatus()).isEqualTo(401);
  }

  private UUID noticeFor(UUID student, String recordRef) {
    String eventId =
        NotificationTestConfig.APPLICATIONS.publish(
            "APPLICATION_REJECTED", student, "APPLICATION", recordRef);
    pollAll();
    return jdbc.queryForObject(
        "SELECT id FROM notice WHERE source_event_id = ?", UUID.class, eventId);
  }
}
