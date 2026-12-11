package vn.edu.hust.dmhust.modules.application.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static vn.edu.hust.dmhust.modules.application.domain.ApplicationStatus.APPROVED;
import static vn.edu.hust.dmhust.modules.application.domain.ApplicationStatus.REJECTED;
import static vn.edu.hust.dmhust.modules.application.domain.ApplicationStatus.SUBMITTED;
import static vn.edu.hust.dmhust.modules.application.domain.ApplicationStatus.UNDER_REVIEW;
import static vn.edu.hust.dmhust.modules.application.domain.ApplicationStatus.WITHDRAWN;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import vn.edu.hust.dmhust.platform.error.DomainException;

/** S2-F13 T012: the transitions of data-model.md "States". */
class ApplicationStateTest {

  private static final ApplicationState SUBMITTED_ = ApplicationState.of(SUBMITTED);
  private static final ApplicationState UNDER_REVIEW_ = ApplicationState.of(UNDER_REVIEW);
  private static final ApplicationState APPROVED_ = ApplicationState.of(APPROVED);
  private static final ApplicationState ALLOCATED = new ApplicationState(APPROVED, true);
  private static final ApplicationState REJECTED_ = ApplicationState.of(REJECTED);
  private static final ApplicationState WITHDRAWN_ = ApplicationState.of(WITHDRAWN);

  private static void refused(String code, Executable command) {
    assertThatThrownBy(command::execute)
        .isInstanceOfSatisfying(DomainException.class, e -> assertThat(e.code()).isEqualTo(code));
  }

  @Test
  void onlySubmittedAndUnderReviewAreReviewable() {
    assertThat(SUBMITTED_.review(ReviewResult.APPROVED)).isEqualTo(APPROVED_);
    assertThat(UNDER_REVIEW_.review(ReviewResult.REJECTED)).isEqualTo(REJECTED_);
    for (ApplicationState other :
        new ApplicationState[] {APPROVED_, ALLOCATED, REJECTED_, WITHDRAWN_}) {
      refused("APPLICATION_STATE_CONFLICT", () -> other.review(ReviewResult.APPROVED));
    }
  }

  @Test
  @Tag("AC-S2-F13-004-02")
  void editingAnApprovedApplicationSendsItBackToReviewAndOutOfTheQueue() {
    assertThat(APPROVED_.inQueue()).isTrue();

    ApplicationState edited = APPROVED_.edit();

    assertThat(edited).isEqualTo(UNDER_REVIEW_);
    assertThat(edited.inQueue()).isFalse();
    assertThat(edited.review(ReviewResult.APPROVED).inQueue()).isTrue();
  }

  @Test
  void editingSubmittedOrUnderReviewKeepsTheStatus() {
    assertThat(SUBMITTED_.edit()).isEqualTo(SUBMITTED_);
    assertThat(UNDER_REVIEW_.edit()).isEqualTo(UNDER_REVIEW_);
    refused("APPLICATION_ALLOCATED", ALLOCATED::edit);
    refused("APPLICATION_STATE_CONFLICT", REJECTED_::edit);
    refused("APPLICATION_STATE_CONFLICT", WITHDRAWN_::edit);
  }

  @Test
  @Tag("AC-S2-F13-004-04")
  void anActiveUnallocatedApplicationCanBeWithdrawnAndLeavesTheQueue() {
    for (ApplicationState active : new ApplicationState[] {SUBMITTED_, UNDER_REVIEW_, APPROVED_}) {
      ApplicationState withdrawn = active.withdraw();
      assertThat(withdrawn).isEqualTo(WITHDRAWN_);
      assertThat(withdrawn.inQueue()).isFalse();
    }
  }

  @Test
  void withdrawalIsRefusedOnceAllocatedOrAfterAFinalStatus() {
    refused("APPLICATION_ALLOCATED", ALLOCATED::withdraw);
    refused("APPLICATION_STATE_CONFLICT", REJECTED_::withdraw);
    refused("APPLICATION_STATE_CONFLICT", WITHDRAWN_::withdraw);
  }

  @Test
  void onlyARejectedApplicationCanBeApprovedByAnUpheldAppeal() {
    assertThat(REJECTED_.upholdAppeal()).isEqualTo(APPROVED_);
    for (ApplicationState other :
        new ApplicationState[] {SUBMITTED_, UNDER_REVIEW_, APPROVED_, ALLOCATED, WITHDRAWN_}) {
      refused("APPLICATION_STATE_CONFLICT", other::upholdAppeal);
    }
  }

  @Test
  void onlyAnApprovedUnallocatedApplicationIsInTheQueue() {
    assertThat(APPROVED_.inQueue()).isTrue();
    assertThat(ALLOCATED.inQueue()).isFalse();
    assertThat(SUBMITTED_.inQueue()).isFalse();
    assertThat(REJECTED_.inQueue()).isFalse();
    assertThatThrownBy(() -> new ApplicationState(SUBMITTED, true))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
