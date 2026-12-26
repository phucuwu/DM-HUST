package vn.edu.hust.dmhust.modules.accommodation.application.allocation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataAccessResourceFailureException;
import vn.edu.hust.dmhust.modules.application.contract.AllocationClaim;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue;
import vn.edu.hust.dmhust.platform.error.DomainException;

/** S2-F14 R-14: 2.04's refusals become 2.05's codes, and a missing producer holds. */
class ApplicationAllocationsTest {

  private static ApplicationAllocations with(AllocationQueue queue, AllocationClaim claim) {
    StaticListableBeanFactory beans = new StaticListableBeanFactory();
    if (queue != null) {
      beans.addBean("queue", queue);
    }
    if (claim != null) {
      beans.addBean("claim", claim);
    }
    return new ApplicationAllocations(
        beans.getBeanProvider(AllocationQueue.class), beans.getBeanProvider(AllocationClaim.class));
  }

  private static AllocationClaim refusing(RuntimeException refusal) {
    return (id, revision) -> {
      throw refusal;
    };
  }

  private static void assertCode(
      org.assertj.core.api.ThrowableAssert.ThrowingCallable call, String code) {
    assertThatThrownBy(call)
        .isInstanceOfSatisfying(DomainException.class, e -> assertThat(e.code()).isEqualTo(code));
  }

  @Test
  @Tag("AC-S2-F14-001-05")
  @Tag("AC-S2-F14-001-12")
  void everyRefusalOfTheClaimHasItsOwnCode() {
    Map<String, String> codes =
        Map.of(
            "APPLICATION_NOT_FOUND", "NOT_FOUND",
            "APPLICATION_REVISION_CHANGED", "APPLICATION_REVISION_CHANGED",
            "APPLICATION_NOT_APPROVED", "APPLICATION_NOT_APPROVED",
            "APPLICATION_ALREADY_ALLOCATED", "APPLICATION_ALREADY_ALLOCATED",
            "ALLOCATION_CLOSED", "ALLOCATION_CLOSED",
            "ACCOUNT_INACTIVE", "STUDENT_ACCOUNT_INACTIVE",
            "STUDENT_NOT_STUDYING", "STUDENT_NOT_STUDYING");
    codes.forEach((theirs, ours) -> {
      var allocations = with(null, refusing(DomainException.conflict(theirs, "x")));
      assertCode(() -> allocations.claim(UUID.randomUUID(), 1), ours);
    });
  }

  @Test
  @Tag("AC-S2-F14-001-10")
  void aMissingOrUnreachableProducerHoldsTheAllocation() {
    var missing = with(null, null);
    assertCode(() -> missing.queue(Instant.EPOCH), "ALLOCATION_HELD");
    assertCode(() -> missing.claim(UUID.randomUUID(), 1), "ALLOCATION_HELD");

    var unreachable = with(null, refusing(new DataAccessResourceFailureException("down")));
    assertCode(() -> unreachable.claim(UUID.randomUUID(), 1), "ALLOCATION_HELD");
  }

  @Test
  void contentionIsNotTranslated() {
    var contended = with(null, refusing(new CannotAcquireLockException("timeout")));

    assertThatThrownBy(() -> contended.claim(UUID.randomUUID(), 1))
        .isInstanceOf(CannotAcquireLockException.class);
  }
}
