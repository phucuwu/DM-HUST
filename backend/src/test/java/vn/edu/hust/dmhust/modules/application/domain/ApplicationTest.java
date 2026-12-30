package vn.edu.hust.dmhust.modules.application.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.platform.error.DomainException;

/** S2-F13 T030: the application aggregate, without Spring. */
class ApplicationTest {

  private static final Instant T0 = Instant.parse("2026-11-20T03:00:00Z");
  private static final Instant T1 = Instant.parse("2026-11-21T03:00:00Z");
  private static final ApplicationDetails DETAILS =
      new ApplicationDetails(
          new StayRange(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 6, 30)), " ", false, true);
  private static final ApplicationDetails NEXT =
      new ApplicationDetails(
          new StayRange(LocalDate.of(2027, 2, 1), LocalDate.of(2027, 6, 30)),
          "Tầng thấp",
          true,
          false);

  private static Application submitted() {
    return Application.submit(
        UUID.randomUUID(),
        "APP-2026-000001",
        UUID.randomUUID(),
        UUID.randomUUID(),
        DETAILS,
        true,
        T0);
  }

  private static Application stored(ApplicationStatus status, Instant allocatedAt) {
    return Application.restore(
        UUID.randomUUID(),
        "APP-2026-000002",
        UUID.randomUUID(),
        UUID.randomUUID(),
        true,
        T0,
        status,
        DETAILS,
        T0,
        3,
        allocatedAt,
        null,
        null);
  }

  private static void refused(ThrowingCallable call, String code) {
    assertThatThrownBy(call)
        .isInstanceOfSatisfying(DomainException.class, e -> assertThat(e.code()).isEqualTo(code));
  }

  @Test
  @Tag("AC-S2-F13-002-01")
  void aNewApplicationIsSubmittedAtItsApplicationTime() {
    Application a = submitted();

    assertThat(a.status()).isEqualTo(ApplicationStatus.SUBMITTED);
    assertThat(a.submittedAt()).isEqualTo(T0).isEqualTo(a.applicationTime());
    assertThat(a.revision()).isEqualTo(1);
    assertThat(a.details().preferences()).as("blank becomes empty").isNull();
    refused(
        () ->
            Application.submit(
                UUID.randomUUID(), "R", UUID.randomUUID(), UUID.randomUUID(), DETAILS, false, T0),
        "VALIDATION_FAILED");
  }

  @Test
  @Tag("AC-S2-F13-002-04")
  void reversedStayDatesAreRefused() {
    refused(
        () -> new StayRange(LocalDate.of(2027, 6, 30), LocalDate.of(2027, 1, 1)),
        "VALIDATION_FAILED");
    refused(
        () -> new ApplicationDetails(DETAILS.stay(), "x".repeat(501), false, false),
        "VALIDATION_FAILED");
  }

  @Test
  @Tag("AC-S2-F13-004-01")
  void anEditKeepsTheSubmissionTimeAndMovesTheApplicationTime() {
    Application a = submitted();

    a.edit(NEXT, T1);

    assertThat(a.submittedAt()).isEqualTo(T0);
    assertThat(a.applicationTime()).isEqualTo(T1);
    assertThat(a.revision()).isEqualTo(2);
    assertThat(a.details()).isEqualTo(NEXT);
    refused(() -> a.requireRevision(1L), "APPLICATION_REVISION_CHANGED");
    refused(() -> a.requireRevision(null), "APPLICATION_REVISION_CHANGED");
  }

  @Test
  @Tag("AC-S2-F13-004-02")
  void anEditedApprovalGoesBackToReview() {
    Application a = stored(ApplicationStatus.APPROVED, null);

    a.edit(NEXT, T1);

    assertThat(a.status()).isEqualTo(ApplicationStatus.UNDER_REVIEW);
  }

  @Test
  @Tag("AC-S2-F13-004-04")
  void activeUnallocatedApplicationsCanBeWithdrawnOnce() {
    for (ApplicationStatus status :
        new ApplicationStatus[] {
          ApplicationStatus.SUBMITTED, ApplicationStatus.UNDER_REVIEW, ApplicationStatus.APPROVED
        }) {
      Application a = stored(status, null);
      a.withdraw("  Đã có chỗ ở  ", T1);
      assertThat(a.status()).isEqualTo(ApplicationStatus.WITHDRAWN);
      assertThat(a.withdrawalReason()).isEqualTo("Đã có chỗ ở");
      assertThat(a.withdrawnAt()).isEqualTo(T1);
      assertThat(a.revision()).isEqualTo(4);
    }
    Application blank = stored(ApplicationStatus.SUBMITTED, null);
    blank.withdraw(null, T1);
    assertThat(blank.withdrawalReason()).isNull();

    refused(
        () -> stored(ApplicationStatus.REJECTED, null).withdraw(null, T1),
        "APPLICATION_STATE_CONFLICT");
    refused(
        () -> stored(ApplicationStatus.WITHDRAWN, null).withdraw(null, T1),
        "APPLICATION_STATE_CONFLICT");
  }

  @Test
  @Tag("AC-S2-F13-004-03")
  @Tag("AC-S2-F13-004-05")
  void anAllocatedApplicationCannotBeEditedOrWithdrawn() {
    refused(() -> stored(ApplicationStatus.APPROVED, T0).edit(NEXT, T1), "APPLICATION_ALLOCATED");
    refused(
        () -> stored(ApplicationStatus.APPROVED, T0).withdraw(null, T1), "APPLICATION_ALLOCATED");
  }

  @Test
  @Tag("AC-S2-F13-007-01")
  void aClaimMarksAnApprovedApplicationAllocatedOnce() {
    Application a = stored(ApplicationStatus.APPROVED, null);

    a.claim(T1);

    assertThat(a.allocatedAt()).isEqualTo(T1);
    assertThat(a.status()).isEqualTo(ApplicationStatus.APPROVED);
    assertThat(a.revision()).isEqualTo(4);
    refused(() -> a.claim(T1), "APPLICATION_ALREADY_ALLOCATED");
    assertThat(a.revision()).isEqualTo(4);
  }

  @Test
  @Tag("AC-S2-F13-007-02")
  void onlyAnApprovedApplicationCanBeClaimed() {
    for (ApplicationStatus status : ApplicationStatus.values()) {
      if (status != ApplicationStatus.APPROVED) {
        Application a = stored(status, null);
        refused(() -> a.claim(T1), "APPLICATION_NOT_APPROVED");
        assertThat(a.allocatedAt()).isNull();
        assertThat(a.revision()).isEqualTo(3);
      }
    }
  }
}
