package vn.edu.hust.dmhust.modules.application.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/** S2-F13 T056: an appeal against a rejection. */
class AppealTest {

  private static final BusinessCalendar CALENDAR =
      new BusinessCalendar(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
  private static final UUID STAFF = UUID.randomUUID();

  private static Instant vn(String local) {
    return LocalDateTime.parse(local).toInstant(ZoneOffset.ofHours(7));
  }

  private static ReviewDecision rejection() {
    Application a =
        Application.submit(
            UUID.randomUUID(),
            "APP-2026-000002",
            UUID.randomUUID(),
            UUID.randomUUID(),
            new ApplicationDetails(
                new StayRange(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 6, 30)),
                null,
                false,
                false),
            true,
            vn("2026-11-20T07:00:00"));
    return ReviewDecision.reject(a, 1, "Thiếu giấy tờ", STAFF, vn("2026-11-24T07:00:00"), CALENDAR);
  }

  private static String code(Runnable action) {
    try {
      action.run();
    } catch (DomainException e) {
      return e.code();
    }
    return null;
  }

  @Test
  @Tag("AC-S2-F13-008-01")
  void anAppealIsAcceptedUntilMidnightStartingTheEighthDay() {
    ReviewDecision r = rejection();

    Appeal appeal = Appeal.file(r, " Tôi có giấy tờ ", vn("2026-12-01T23:59:00"));
    assertThat(appeal.status()).isEqualTo(AppealStatus.PENDING);
    assertThat(appeal.reason()).isEqualTo("Tôi có giấy tờ");
    assertThat(appeal.rejectionReviewId()).isEqualTo(r.id());
    assertThat(code(() -> Appeal.file(r, "Tôi có giấy tờ", vn("2026-12-02T00:00:00"))))
        .isEqualTo("APPEAL_WINDOW_CLOSED");
    assertThat(code(() -> Appeal.file(r, "  ", vn("2026-11-25T00:00:00"))))
        .isEqualTo("VALIDATION_FAILED");
  }

  @Test
  @Tag("AC-S2-F13-008-04")
  void anAppealIsDecidedOnceAndADismissalNeedsANote() {
    Appeal upheld = Appeal.file(rejection(), "Tôi có giấy tờ", vn("2026-11-25T08:00:00"));
    upheld.uphold(null, STAFF, vn("2026-11-26T08:00:00"));
    assertThat(upheld.status()).isEqualTo(AppealStatus.UPHELD);
    assertThat(upheld.decidedBy()).isEqualTo(STAFF);
    assertThat(code(() -> upheld.dismiss("Không đủ", STAFF, vn("2026-11-27T08:00:00"))))
        .isEqualTo("APPEAL_DECIDED");

    Appeal dismissed = Appeal.file(rejection(), "Tôi có giấy tờ", vn("2026-11-25T08:00:00"));
    assertThat(code(() -> dismissed.dismiss(" ", STAFF, vn("2026-11-26T08:00:00"))))
        .isEqualTo("VALIDATION_FAILED");
    dismissed.dismiss("Không đủ căn cứ", STAFF, vn("2026-11-26T08:00:00"));
    assertThat(dismissed.status()).isEqualTo(AppealStatus.DISMISSED);
  }

  @Test
  void anUpheldAppealApprovesTheRejectedApplication() {
    Application a =
        Application.submit(
            UUID.randomUUID(),
            "APP-2026-000003",
            UUID.randomUUID(),
            UUID.randomUUID(),
            new ApplicationDetails(
                new StayRange(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 6, 30)),
                null,
                false,
                false),
            true,
            vn("2026-11-20T07:00:00"));
    a.decide(ReviewResult.REJECTED);
    a.applyUpheldAppeal();

    assertThat(a.status()).isEqualTo(ApplicationStatus.APPROVED);
    assertThat(a.revision()).isEqualTo(3);
  }
}
