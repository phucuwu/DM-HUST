package vn.edu.hust.dmhust.modules.accommodation.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.platform.error.DomainException;

class ClearanceTest {

  private static final Instant OPENED = Instant.parse("2027-02-01T03:00:00Z");
  private static final Instant LATER = OPENED.plusSeconds(3600);

  private final Clearance pending =
      Clearance.pending(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), OPENED);

  private static ClearanceEvaluation blockedBy(ClearanceBlock... blocks) {
    return new ClearanceEvaluation(LATER, LATER, 7, 5, List.of(blocks));
  }

  @Test
  @Tag("AC-S2-F14-006-03")
  void onlyAnUnblockedEvaluationFinalizes() {
    for (ClearanceBlock block : ClearanceBlock.values()) {
      Clearance still = pending.evaluated(blockedBy(block));
      assertThat(still.status()).isEqualTo(Clearance.Status.PENDING);
      assertThat(still.finalizedAt()).isNull();
      assertThat(still.evaluation().blocks()).containsExactly(block);
    }

    Clearance done = pending.evaluated(blockedBy());

    assertThat(done.status()).isEqualTo(Clearance.Status.FINAL);
    assertThat(done.finalizedAt()).isEqualTo(LATER);
    assertThat(done.openedAt()).isEqualTo(OPENED);
  }

  @Test
  @Tag("AC-S2-F14-006-04")
  void aFinalOrVoidClearanceIsNeverEvaluated() {
    Clearance done = pending.evaluated(blockedBy());

    assertThatThrownBy(() -> done.evaluated(blockedBy())).isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> pending.voided(LATER, "Reversed").evaluated(blockedBy()))
        .isInstanceOf(IllegalStateException.class);
    assertThat(done.voided(LATER, "Reversed").finalizedAt()).as("kept").isEqualTo(LATER);
  }

  @Test
  @Tag("AC-S2-F14-006-08")
  void anItemIsResolvedOnce() {
    UUID staff = UUID.randomUUID();
    ClearanceReviewItem item =
        ClearanceReviewItem.raised(
            UUID.randomUUID(),
            pending.id(),
            UUID.randomUUID(),
            blockedBy(ClearanceBlock.POSITIVE_POSTED_BALANCE));

    ClearanceReviewItem resolved = item.resolve(staff, "Called the student", LATER);

    assertThat(resolved.resolvedBy()).isEqualTo(staff);
    assertThat(resolved.resolvedAt()).isEqualTo(LATER);
    assertThat(resolved.note()).isEqualTo("Called the student");
    assertThatThrownBy(() -> resolved.resolve(staff, null, LATER))
        .isInstanceOfSatisfying(
            DomainException.class,
            e -> assertThat(e.code()).isEqualTo("CLEARANCE_REVIEW_ITEM_RESOLVED"));
  }

  @Test
  @Tag("AC-S2-F14-006-08")
  void aNoteIsOptionalAndHasAtMost1000CodePoints() {
    assertThat(ClearanceReviewItem.validNote(null)).isNull();
    assertThat(ClearanceReviewItem.validNote("  ")).isNull();
    assertThat(ClearanceReviewItem.validNote(" ok ")).isEqualTo("ok");
    String longest = "\uD83C\uDFE0".repeat(1000);
    assertThat(ClearanceReviewItem.validNote(longest)).isEqualTo(longest);
    assertThatThrownBy(() -> ClearanceReviewItem.validNote("x".repeat(1001)))
        .isInstanceOfSatisfying(
            DomainException.class, e -> assertThat(e.code()).isEqualTo("VALIDATION_FAILED"));
  }
}
