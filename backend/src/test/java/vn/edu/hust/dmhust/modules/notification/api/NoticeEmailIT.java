package vn.edu.hust.dmhust.modules.notification.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import vn.edu.hust.dmhust.modules.identity.contract.AccountLifecycle;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.notification.application.delivery.ManageDeliveryHandler;
import vn.edu.hust.dmhust.modules.notification.domain.Notice;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeKind;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.modules.notification.domain.OwningTeam;
import vn.edu.hust.dmhust.modules.notification.domain.repository.write.NoticeWriteRepository;
import vn.edu.hust.dmhust.modules.notification.support.NotificationIT;
import vn.edu.hust.dmhust.modules.notification.support.NotificationTestConfig;
import vn.edu.hust.dmhust.platform.mail.OutgoingMail;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * S2-F17 T113, quickstart scenarios 18 and 22: a notice is emailed while the student's preference
 * allows it, and the preference is the student's own. Email goes to {@code RecordingMailPort}.
 */
class NoticeEmailIT extends NotificationIT {

  private static final String PREFERENCE = "/api/me/notification-preference";

  @Autowired private ManageDeliveryHandler deliveries;
  @Autowired private AccountLifecycle lifecycle;
  @Autowired private NoticeWriteRepository noticeWrites;

  @BeforeEach
  void quietMail() {
    NotificationTestConfig.MAIL.reset();
  }

  @Test
  @Tag("AC-S2-F17-003-01")
  void withNoPreferenceANoticeGivesOneEmailWithTheLimitedText() throws Exception {
    Session student = fx.approved("eml-default");
    String address = emailOf(student.accountId());
    String eventId =
        NotificationTestConfig.APPLICATIONS.publish(
            "APPLICATION_APPROVED", student.accountId(), "APPLICATION", "APP-EML-1");
    pollAll();

    deliverAll();
    deliverAll();

    List<OutgoingMail> mails = NotificationTestConfig.MAIL.sentTo(address);
    assertThat(mails).hasSize(1);
    OutgoingMail mail = mails.get(0);
    assertThat(mail.subject()).contains("APP-EML-1");
    assertThat(mail.body()).contains("APP-EML-1").contains("Mở DMS để xem chi tiết");
    Map<String, Object> row = deliveryOf(eventId);
    assertThat(row.get("status")).isEqualTo("SENT");
    assertThat(row.get("sent_at")).isNotNull();
    assertThat(row.get("next_attempt_at")).isNull();
    assertThat(((Number) row.get("attempts")).intValue()).isEqualTo(1);
    assertThat(data(get("/api/me/notices", student)).get("unreadCount").asLong()).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F17-003-02")
  void afterAnOptOutTheNextNoticeIsListedButNotEmailed() throws Exception {
    Session student = fx.approved("eml-optout");
    String address = emailOf(student.accountId());

    MockHttpServletResponse off = put(PREFERENCE, student, Map.of("businessEmails", false));
    assertThat(off.getStatus()).as(off.getContentAsString()).isEqualTo(200);
    assertThat(data(off).get("businessEmails").asBoolean()).isFalse();
    String eventId =
        NotificationTestConfig.RESIDENCY.publish(
            "ROOM_ALLOCATED", student.accountId(), "ASSIGNMENT", "ASG-EML-OFF");
    pollAll();
    deliverAll();

    assertThat(NotificationTestConfig.MAIL.sentTo(address)).isEmpty();
    assertThat(deliveryOf(eventId).get("status")).isEqualTo("SUPPRESSED");
    assertThat(data(get("/api/me/notices", student)).get("items").get(0).get("recordRef").asText())
        .isEqualTo("ASG-EML-OFF");
  }

  @Test
  @Tag("AC-S2-F17-003-02")
  void optingBackInEmailsOnlyLaterNotices() throws Exception {
    Session student = fx.approved("eml-optin");
    String address = emailOf(student.accountId());
    put(PREFERENCE, student, Map.of("businessEmails", false));
    String before =
        NotificationTestConfig.APPLICATIONS.publish(
            "APPLICATION_REJECTED", student.accountId(), "APPLICATION", "APP-EML-BEFORE");
    pollAll();

    MockHttpServletResponse on = put(PREFERENCE, student, Map.of("businessEmails", true));
    assertThat(on.getStatus()).isEqualTo(200);
    String after =
        NotificationTestConfig.APPLICATIONS.publish(
            "APPEAL_DECIDED", student.accountId(), "APPEAL", "APL-EML-AFTER");
    pollAll();
    deliverAll();

    List<OutgoingMail> mails = NotificationTestConfig.MAIL.sentTo(address);
    assertThat(mails).hasSize(1);
    assertThat(mails.get(0).body()).contains("APL-EML-AFTER").doesNotContain("APP-EML-BEFORE");
    assertThat(deliveryOf(before).get("status")).isEqualTo("SUPPRESSED");
    assertThat(deliveryOf(after).get("status")).isEqualTo("SENT");
  }

  @Test
  @Tag("AC-S2-F17-003-03")
  void aStudentReadsAndChangesOnlyTheirOwnPreference() throws Exception {
    Session a = fx.approved("eml-own-a");
    Session b = fx.approved("eml-own-b");

    MockHttpServletResponse initial = get(PREFERENCE, a);
    assertThat(initial.getStatus()).as(initial.getContentAsString()).isEqualTo(200);
    assertThat(data(initial).get("businessEmails").asBoolean()).isTrue();

    assertThat(put(PREFERENCE, a, Map.of("businessEmails", false)).getStatus()).isEqualTo(200);
    assertThat(put(PREFERENCE, a, Map.of("businessEmails", false)).getStatus()).isEqualTo(200);

    assertThat(data(get(PREFERENCE, a)).get("businessEmails").asBoolean()).isFalse();
    assertThat(data(get(PREFERENCE, b)).get("businessEmails").asBoolean()).isTrue();
    assertThat(storedPreference(a.accountId())).isFalse();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM business_email_preference WHERE account_id = ?",
                Long.class,
                b.accountId()))
        .isZero();
  }

  @Test
  @Tag("AC-S2-F17-003-03")
  void staffAreRefusedAndAMissingOrNonBooleanValueIsInvalid() throws Exception {
    Session student = fx.approved("eml-invalid");
    Session staff = fx.staff(RoleCode.ACCOMMODATION_STAFF);

    MockHttpServletResponse staffRead = get(PREFERENCE, staff);
    assertThat(staffRead.getStatus()).isEqualTo(403);
    assertThat(code(staffRead)).isEqualTo("FORBIDDEN");
    MockHttpServletResponse staffWrite = put(PREFERENCE, staff, Map.of("businessEmails", false));
    assertThat(staffWrite.getStatus()).isEqualTo(403);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM business_email_preference WHERE account_id = ?",
                Long.class,
                staff.accountId()))
        .isZero();

    for (Object body :
        new Object[] {
          Map.of(),
          Map.of("businessEmails", "no"),
          Map.of("businessEmails", "true"),
          Map.of("businessEmails", 0),
          "false"
        }) {
      MockHttpServletResponse invalid = put(PREFERENCE, student, body);
      assertThat(invalid.getStatus())
          .as("%s: %s", body, invalid.getContentAsString())
          .isEqualTo(400);
      assertThat(code(invalid)).isEqualTo("VALIDATION_FAILED");
    }
    assertThat(data(get(PREFERENCE, student)).get("businessEmails").asBoolean()).isTrue();
  }

  /** 2.03 recovery email ignores the business-email preference (AC 003-03, last sentence). */
  @Test
  @Tag("AC-S2-F17-003-03")
  void aRecoveryEmailIsSentWhateverThePreference() throws Exception {
    Session student = fx.approved("eml-recovery");
    String address = emailOf(student.accountId());
    assertThat(put(PREFERENCE, student, Map.of("businessEmails", false)).getStatus())
        .isEqualTo(200);

    MockHttpServletResponse requested =
        mvc.perform(
                MockMvcRequestBuilders.post("/api/auth/password-reset-requests")
                    .with(csrf())
                    .with(request -> {
                      request.setRemoteAddr("10.208.3.3");
                      return request;
                    })
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(Map.of("email", address))))
            .andReturn()
            .getResponse();

    assertThat(requested.getStatus()).as(requested.getContentAsString()).isEqualTo(202);
    assertThat(NotificationTestConfig.MAIL.sentTo(address))
        .singleElement()
        .satisfies(mail -> assertThat(mail.subject()).contains("Đặt lại mật khẩu"));
  }

  @Test
  @Tag("AC-S2-F17-005-05")
  void aSuppressedDeliveryIsNeverAttemptedAndNeverAFailure() throws Exception {
    Session student = fx.approved("eml-suppressed");
    String address = emailOf(student.accountId());
    put(PREFERENCE, student, Map.of("businessEmails", false));
    String eventId =
        NotificationTestConfig.APPLICATIONS.publish(
            "APPLICATION_APPROVED", student.accountId(), "APPLICATION", "APP-EML-SUP");
    pollAll();

    NotificationTestConfig.MAIL.failNext(10);
    deliverAll();
    NotificationTestConfig.MAIL.reset();
    deliverAll();

    Map<String, Object> row = deliveryOf(eventId);
    assertThat(row.get("status")).isEqualTo("SUPPRESSED");
    assertThat(((Number) row.get("attempts")).intValue()).isZero();
    assertThat(row.get("last_error_class")).isNull();
    assertThat(row.get("next_attempt_at")).isNull();
    assertThat(NotificationTestConfig.MAIL.sentTo(address)).isEmpty();
  }

  @Test
  @Tag("AC-S2-F17-005-05")
  void anInactiveAccountOrAMissingAddressIsSuppressedWithoutAnAttempt() throws Exception {
    Session student = fx.approved("eml-inactive");
    String address = emailOf(student.accountId());
    String inactiveEvent =
        NotificationTestConfig.APPLICATIONS.publish(
            "APPLICATION_APPROVED", student.accountId(), "APPLICATION", "APP-EML-INACTIVE");
    UUID unknown = UUID.randomUUID();
    String noAddressEvent =
        NotificationTestConfig.RESIDENCY.publish(
            "ROOM_TRANSFERRED", unknown, "ASSIGNMENT", "ASG-EML-NOADDR");
    pollAll();
    lifecycle.deactivate(fx.administrator().accountId(), student.accountId(), "Left the dormitory");

    deliverAll();

    assertThat(NotificationTestConfig.MAIL.sentTo(address)).isEmpty();
    for (String eventId : List.of(inactiveEvent, noAddressEvent)) {
      Map<String, Object> row = deliveryOf(eventId);
      assertThat(row.get("status")).as(eventId).isEqualTo("SUPPRESSED");
      assertThat(((Number) row.get("attempts")).intValue()).isZero();
      assertThat(row.get("last_error_class")).isNull();
      assertThat(row.get("next_attempt_at")).isNull();
    }
    assertThat(NotificationTestConfig.MAIL.sent())
        .noneMatch(mail -> mail.body().contains("ASG-EML-NOADDR"));
  }

  /**
   * A reminder notice goes through the same delivery path (AC 003-01 "notice or reminder"). The
   * reminder job is US-004 (⏳C), so the notice is written here as that job will write it: through
   * {@code createIfAbsent} and {@code createDeliveries}.
   */
  @Test
  @Tag("AC-S2-F17-003-01")
  @Tag("AC-S2-F17-003-02")
  void aReminderIsEmailedWhileEnabledAndSuppressedAfterAnOptOut() throws Exception {
    Session student = fx.approved("eml-reminder");
    String address = emailOf(student.accountId());
    String first = reminder(student.accountId(), NoticeKind.REMINDER_BEFORE_DUE, "INV-EML-R1");
    deliverAll();
    put(PREFERENCE, student, Map.of("businessEmails", false));
    String second = reminder(student.accountId(), NoticeKind.REMINDER_FIRST_OVERDUE, "INV-EML-R2");
    deliverAll();

    List<OutgoingMail> mails = NotificationTestConfig.MAIL.sentTo(address);
    assertThat(mails).hasSize(1);
    assertThat(mails.get(0).body()).contains("INV-EML-R1").contains("Mở DMS để xem chi tiết");
    assertThat(deliveryOf(first).get("status")).isEqualTo("SENT");
    assertThat(deliveryOf(second).get("status")).isEqualTo("SUPPRESSED");
    assertThat(noticesOf(student.accountId())).isEqualTo(2);
  }

  private String reminder(UUID student, NoticeKind kind, String invoice) {
    String eventId = invoice + ":" + kind.name();
    Instant now = Instant.now();
    List<UUID> created =
        noticeWrites.createIfAbsent(
            List.of(
                new Notice(
                    UUID.randomUUID(),
                    student,
                    NoticeSource.REMINDER,
                    eventId,
                    kind,
                    "INVOICE",
                    invoice,
                    Optional.empty(),
                    OwningTeam.FINANCE,
                    now,
                    now,
                    Optional.empty())));
    noticeWrites.createDeliveries(created, now);
    return eventId;
  }

  private void deliverAll() {
    while (deliveries.deliverDue(50) == 50) {
      // keep sending until no due delivery is left
    }
  }

  private Map<String, Object> deliveryOf(String eventId) {
    return jdbc.queryForMap(
        "SELECT d.* FROM notice_delivery d JOIN notice n ON n.id = d.notice_id"
            + " WHERE n.source_event_id = ?",
        eventId);
  }

  private boolean storedPreference(UUID account) {
    return jdbc.queryForObject(
        "SELECT emails_enabled FROM business_email_preference WHERE account_id = ?",
        Boolean.class,
        account);
  }
}
