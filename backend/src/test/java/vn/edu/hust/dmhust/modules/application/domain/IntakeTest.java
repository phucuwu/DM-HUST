package vn.edu.hust.dmhust.modules.application.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.platform.error.DomainException;

/** S2-F13 T014, T020: intake drafts, publication, the review deadline and cancellation. */
class IntakeTest {

  static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
  static final UUID STAFF = UUID.randomUUID();

  static Instant vn(String localDateTime) {
    return LocalDateTime.parse(localDateTime).toInstant(ZoneOffset.ofHours(7));
  }

  static IntakeDraft complete() {
    return new IntakeDraft(
        "Đợt 1 năm học 2027",
        vn("2027-06-01T08:00:00"),
        vn("2027-06-15T17:00:00"),
        LocalDate.parse("2027-08-15"),
        LocalDate.parse("2028-06-30"),
        null,
        vn("2027-07-15T17:00:00"),
        "Sinh viên đang học",
        Map.of(
            "DISABILITY", List.of("Giấy xác nhận khuyết tật"),
            "FINANCIAL_HARDSHIP", List.of("Giấy xác nhận hộ nghèo")));
  }

  static IntakeDraft without(String field) {
    IntakeDraft d = complete();
    return new IntakeDraft(
        d.name(),
        field.equals("opensAt") ? null : d.opensAt(),
        field.equals("closesAt") ? null : d.closesAt(),
        field.equals("stayStart") ? null : d.stayStart(),
        field.equals("stayEnd") ? null : d.stayEnd(),
        d.reviewDeadline(),
        field.equals("allocationClosesAt") ? null : d.allocationClosesAt(),
        d.eligibilityText(),
        field.equals("documentRules")
            ? Map.of("DISABILITY", List.of("Giấy xác nhận khuyết tật"))
            : d.documentRules());
  }

  private static String code(Throwable failure) {
    return ((DomainException) failure).code();
  }

  @Test
  @Tag("AC-S2-F13-001-01")
  void eachMissingFieldRefusesPublicationAndLeavesTheIntakeUnpublished() {
    for (String field :
        List.of("opensAt", "closesAt", "stayStart", "stayEnd", "allocationClosesAt")) {
      Intake intake = Intake.create(UUID.randomUUID(), without(field));
      assertThatThrownBy(() -> intake.publish(vn("2027-05-01T00:00:00"), STAFF, VIETNAM))
          .satisfies(e -> assertThat(code(e)).isEqualTo("INTAKE_INCOMPLETE"))
          .hasMessageContaining(field);
      assertThat(intake.isPublished()).isFalse();
    }
    Intake noRules = Intake.create(UUID.randomUUID(), without("documentRules"));
    assertThatThrownBy(() -> noRules.publish(vn("2027-05-01T00:00:00"), STAFF, VIETNAM))
        .hasMessageContaining("documentRules.FINANCIAL_HARDSHIP");
    assertThat(noRules.isPublished()).isFalse();
  }

  @Test
  @Tag("AC-S2-F13-001-01")
  void aCompleteDraftPublishes() {
    Intake intake = Intake.create(UUID.randomUUID(), complete());
    Instant now = vn("2027-05-01T09:00:00");

    intake.publish(now, STAFF, VIETNAM);

    assertThat(intake.isPublished()).isTrue();
    assertThat(intake.publishedAt()).isEqualTo(now);
    assertThat(intake.publishedBy()).isEqualTo(STAFF);
    assertThat(intake.rankingPolicy()).isEqualTo("S2-APP-V1");
  }

  @Test
  @Tag("AC-S2-F13-001-01")
  void datesOutOfOrderAreRefusedEvenInADraft() {
    IntakeDraft d = complete();
    IntakeDraft closesFirst =
        new IntakeDraft(
            d.name(),
            d.closesAt(),
            d.opensAt(),
            d.stayStart(),
            d.stayEnd(),
            null,
            d.allocationClosesAt(),
            null,
            d.documentRules());
    IntakeDraft stayBackwards =
        new IntakeDraft(
            d.name(),
            d.opensAt(),
            d.closesAt(),
            d.stayEnd(),
            d.stayStart(),
            null,
            d.allocationClosesAt(),
            null,
            d.documentRules());
    IntakeDraft allocationBeforeDeadline =
        d.withReviewDeadline(d.allocationClosesAt().plusSeconds(1));

    for (IntakeDraft bad : List.of(closesFirst, stayBackwards, allocationBeforeDeadline)) {
      assertThatThrownBy(() -> Intake.create(UUID.randomUUID(), bad))
          .satisfies(e -> assertThat(code(e)).isEqualTo("VALIDATION_FAILED"));
    }
    // Equal stay dates are a one-day stay.
    Intake.create(
        UUID.randomUUID(),
        new IntakeDraft(
            d.name(),
            d.opensAt(),
            d.closesAt(),
            d.stayStart(),
            d.stayStart(),
            null,
            d.allocationClosesAt(),
            null,
            d.documentRules()));
  }

  @Test
  @Tag("AC-S2-F13-001-01")
  void anUnknownCategoryOrBlankTooLongOrTooManyDocumentsAreRefused() {
    IntakeDraft d = complete();
    for (Map<String, List<String>> rules :
        List.of(
            Map.of("OTHER", List.of("x")),
            Map.<String, List<String>>of("DISABILITY", List.of(" ")),
            Map.of("DISABILITY", List.of("x".repeat(IntakeDraft.DOCUMENT_MAX + 1))),
            Map.of(
                "FINANCIAL_HARDSHIP",
                java.util.Collections.nCopies(IntakeDraft.DOCUMENTS_MAX + 1, "x")))) {
      IntakeDraft bad =
          new IntakeDraft(
              d.name(),
              d.opensAt(),
              d.closesAt(),
              d.stayStart(),
              d.stayEnd(),
              null,
              d.allocationClosesAt(),
              null,
              rules);
      assertThatThrownBy(() -> Intake.create(UUID.randomUUID(), bad))
          .satisfies(e -> assertThat(code(e)).isEqualTo("VALIDATION_FAILED"));
    }
  }

  @Test
  @Tag("AC-S2-F13-001-02")
  void aPublishedIntakeRefusesEveryChange() {
    Intake intake = Intake.create(UUID.randomUUID(), complete());
    intake.publish(vn("2027-05-01T09:00:00"), STAFF, VIETNAM);
    IntakeDraft published = intake.draft();
    IntakeDraft later =
        new IntakeDraft(
            published.name(),
            published.opensAt(),
            published.closesAt().plusSeconds(3600),
            published.stayStart(),
            published.stayEnd(),
            published.reviewDeadline(),
            published.allocationClosesAt(),
            published.eligibilityText(),
            published.documentRules());

    for (IntakeDraft change : List.of(later, published)) {
      assertThatThrownBy(() -> intake.edit(change))
          .satisfies(e -> assertThat(code(e)).isEqualTo("INTAKE_PUBLISHED"));
    }
    assertThatThrownBy(() -> intake.publish(vn("2027-05-02T09:00:00"), STAFF, VIETNAM))
        .satisfies(e -> assertThat(code(e)).isEqualTo("INTAKE_PUBLISHED"));
    assertThat(intake.draft()).isEqualTo(published);
  }

  @Test
  @Tag("AC-S2-F13-001-02")
  void aDraftEditReportsWhetherAnythingChanged() {
    Intake intake = Intake.create(UUID.randomUUID(), complete());

    assertThat(intake.edit(complete())).isFalse();
    assertThat(intake.edit(without("stayEnd"))).isTrue();
    assertThat(intake.draft().stayEnd()).isNull();
  }

  @Test
  @Tag("AC-S2-F13-001-05")
  void withoutADeadlinePublishingUsesTheEndOfTheSeventhDayAfterClosing() {
    Intake intake = Intake.create(UUID.randomUUID(), complete());

    intake.publish(vn("2027-05-01T09:00:00"), STAFF, VIETNAM);

    // Closes 15 June 17:00; the seventh day after is 22 June, ending at 00:00 on 23 June.
    assertThat(intake.draft().reviewDeadline()).isEqualTo(vn("2027-06-23T00:00:00"));
  }

  @Test
  @Tag("AC-S2-F13-001-05")
  void theClosingDateIsTakenInVietnamTime() {
    IntakeDraft d = complete();
    // 23:30 on 15 June in Vietnam is 16:30 UTC on the same day; 00:30 on 16 June is 17:30 UTC
    // on 15 June, and must count from 16 June.
    IntakeDraft lateClose =
        new IntakeDraft(
            d.name(),
            d.opensAt(),
            vn("2027-06-16T00:30:00"),
            d.stayStart(),
            d.stayEnd(),
            null,
            d.allocationClosesAt(),
            null,
            d.documentRules());
    Intake intake = Intake.create(UUID.randomUUID(), lateClose);

    intake.publish(vn("2027-05-01T09:00:00"), STAFF, VIETNAM);

    assertThat(intake.draft().reviewDeadline()).isEqualTo(vn("2027-06-24T00:00:00"));
  }

  @Test
  @Tag("AC-S2-F13-001-05")
  void aDateWithoutTimeEndsAtMidnightStartingTheNextDay() {
    assertThat(Intake.endOfDay(LocalDate.parse("2027-06-20"), VIETNAM))
        .isEqualTo(vn("2027-06-21T00:00:00"));
  }

  @Test
  @Tag("AC-S2-F13-001-05")
  void aGivenDeadlineIsKeptAndOneNotAfterClosingIsRefused() {
    IntakeDraft d = complete();
    Intake intake =
        Intake.create(UUID.randomUUID(), d.withReviewDeadline(vn("2027-06-20T12:00:00")));
    intake.publish(vn("2027-05-01T09:00:00"), STAFF, VIETNAM);
    assertThat(intake.draft().reviewDeadline()).isEqualTo(vn("2027-06-20T12:00:00"));

    for (Instant bad : List.of(d.closesAt(), d.closesAt().minusSeconds(1))) {
      assertThatThrownBy(() -> Intake.create(UUID.randomUUID(), d.withReviewDeadline(bad)))
          .satisfies(e -> assertThat(code(e)).isEqualTo("VALIDATION_FAILED"));
    }
  }

  @Test
  @Tag("AC-S2-F13-001-05")
  void aDefaultDeadlineAtOrAfterAllocationClosingRefusesPublication() {
    IntakeDraft d = complete();
    IntakeDraft shortAllocation =
        new IntakeDraft(
            d.name(),
            d.opensAt(),
            d.closesAt(),
            d.stayStart(),
            d.stayEnd(),
            null,
            vn("2027-06-20T00:00:00"),
            null,
            d.documentRules());
    Intake intake = Intake.create(UUID.randomUUID(), shortAllocation);

    assertThatThrownBy(() -> intake.publish(vn("2027-05-01T09:00:00"), STAFF, VIETNAM))
        .satisfies(e -> assertThat(code(e)).isEqualTo("VALIDATION_FAILED"));
    assertThat(intake.isPublished()).isFalse();
  }

  @Test
  @Tag("AC-S2-F13-001-07")
  void aPublishedIntakeIsCancelledOnlyBeforeItOpens() {
    Intake early = Intake.create(UUID.randomUUID(), complete());
    early.publish(vn("2027-05-01T09:00:00"), STAFF, VIETNAM);
    Instant justBefore = complete().opensAt().minusMillis(1);

    assertThat(early.cancel(justBefore, STAFF)).isTrue();
    assertThat(early.isCancelled()).isTrue();
    assertThat(early.cancelledBy()).isEqualTo(STAFF);
    assertThat(early.cancel(justBefore, STAFF)).isFalse();
    assertThat(early.isOpenAt(complete().opensAt())).isFalse();

    Intake late = Intake.create(UUID.randomUUID(), complete());
    late.publish(vn("2027-05-01T09:00:00"), STAFF, VIETNAM);
    assertThatThrownBy(() -> late.cancel(complete().opensAt(), STAFF))
        .satisfies(e -> assertThat(code(e)).isEqualTo("INTAKE_ALREADY_OPEN"));
    assertThat(late.isCancelled()).isFalse();
  }

  @Test
  @Tag("AC-S2-F13-001-07")
  void aDraftCannotBeCancelledAndACancelledIntakeCannotBeRestored() {
    Intake draft = Intake.create(UUID.randomUUID(), complete());
    assertThatThrownBy(() -> draft.cancel(vn("2027-05-01T09:00:00"), STAFF))
        .satisfies(e -> assertThat(code(e)).isEqualTo("INTAKE_NOT_PUBLISHED"));

    draft.publish(vn("2027-05-01T09:00:00"), STAFF, VIETNAM);
    draft.cancel(vn("2027-05-02T09:00:00"), STAFF);
    assertThatThrownBy(() -> draft.edit(complete()))
        .satisfies(e -> assertThat(code(e)).isEqualTo("INTAKE_PUBLISHED"));
    assertThatThrownBy(() -> draft.publish(vn("2027-05-03T09:00:00"), STAFF, VIETNAM))
        .satisfies(e -> assertThat(code(e)).isEqualTo("INTAKE_PUBLISHED"));
  }
}
