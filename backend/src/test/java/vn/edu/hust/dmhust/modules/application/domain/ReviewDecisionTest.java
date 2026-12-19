package vn.edu.hust.dmhust.modules.application.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.application.domain.ReviewDecision.Points;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ErrorKind;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/** S2-F13 T055: review decisions on an application. */
class ReviewDecisionTest {

  private static final BusinessCalendar CALENDAR =
      new BusinessCalendar(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
  private static final Instant NOW = vn("2026-11-24T07:00:00");
  private static final UUID STAFF = UUID.randomUUID();

  private static Instant vn(String local) {
    return LocalDateTime.parse(local).toInstant(ZoneOffset.ofHours(7));
  }

  private static Application application(boolean disability, boolean hardship) {
    return Application.submit(
        UUID.randomUUID(),
        "APP-2026-000001",
        UUID.randomUUID(),
        UUID.randomUUID(),
        new ApplicationDetails(
            new StayRange(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 6, 30)),
            null,
            disability,
            hardship),
        true,
        NOW.minusSeconds(86_400));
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
  void approvalScoresTheClaimedCategoriesAndApproves() {
    Application a = application(true, true);
    ReviewDecision d =
        ReviewDecision.approve(a, a.revision(), new Points(1, 1, List.of()), STAFF, NOW, null);
    a.decide(ReviewResult.APPROVED);

    assertThat(a.status()).isEqualTo(ApplicationStatus.APPROVED);
    assertThat(a.revision()).isEqualTo(2);
    assertThat(d.score()).isEqualTo(2);
    assertThat(d.applicationRevision()).isEqualTo(1);
    assertThat(d.appealOpenUntil()).isNull();
    assertThat(d.decidedBy()).isEqualTo(STAFF);
  }

  @Test
  void aPointForAnUnclaimedCategoryIsAValidationError() {
    Application a = application(false, true);

    assertThatThrownBy(
            () -> ReviewDecision.approve(a, 1, new Points(1, 0, List.of()), STAFF, NOW, null))
        .isInstanceOfSatisfying(
            DomainException.class,
            e -> assertThat(e.kind()).isEqualTo(ErrorKind.VALIDATION_FAILED));
    assertThat(
            code(() -> ReviewDecision.approve(a, 1, new Points(0, 2, List.of()), STAFF, NOW, null)))
        .isEqualTo("VALIDATION_FAILED");
  }

  @Test
  @Tag("AC-S2-F13-008-01")
  void aRejectionNeedsAReasonAndOpensTheAppealPeriod() {
    Application a = application(false, false);
    ReviewDecision d = ReviewDecision.reject(a, 1, "  Thiếu giấy tờ ", STAFF, NOW, CALENDAR);

    assertThat(d.reason()).isEqualTo("Thiếu giấy tờ");
    assertThat(d.appealOpenUntil()).isEqualTo(vn("2026-12-02T00:00:00"));
    assertThat(code(() -> ReviewDecision.reject(a, 1, " ", STAFF, NOW, CALENDAR)))
        .isEqualTo("VALIDATION_FAILED");
    assertThat(code(() -> ReviewDecision.reject(a, 1, "x".repeat(1001), STAFF, NOW, CALENDAR)))
        .isEqualTo("VALIDATION_FAILED");
  }

  @Test
  @Tag("AC-S2-F13-005-07")
  void aDecisionOnAnotherStatusOrAStaleRevisionIsRefused() {
    Application a = application(false, false);
    a.decide(ReviewResult.REJECTED);

    assertThat(code(() -> a.decide(ReviewResult.APPROVED))).isEqualTo("APPLICATION_STATE_CONFLICT");
    assertThat(code(() -> a.requireRevision(1L))).isEqualTo("APPLICATION_REVISION_CHANGED");

    Application w = application(false, false);
    w.withdraw(null, NOW);
    assertThat(code(() -> w.decide(ReviewResult.REJECTED))).isEqualTo("APPLICATION_STATE_CONFLICT");
  }

  @Test
  @Tag("AC-S2-F13-005-08")
  void theAutomaticRejectionHasNoReviewerAndCountsFromTheDeadline() {
    Application a = application(false, false);
    Instant deadline = vn("2026-11-24T00:00:00");
    ReviewDecision d = ReviewDecision.rejectAtDeadline(a, 1, deadline, CALENDAR);

    assertThat(d.decidedBy()).isNull();
    assertThat(d.reason()).isEqualTo("Quá hạn xét duyệt");
    assertThat(d.decidedAt()).isEqualTo(deadline);
    assertThat(d.appealOpenUntil()).isEqualTo(vn("2026-12-02T00:00:00"));
  }
}
