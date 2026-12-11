package vn.edu.hust.dmhust.modules.accommodation.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ErrorKind;

/** S2-F14 T008: the pure rules of a cancellation request. */
class CancellationRequestTest {

  private static final Instant T = Instant.parse("2027-01-10T05:00:00Z");
  private static final UUID ASSIGNMENT = UUID.randomUUID();

  @Test
  @Tag("AC-S2-F14-004-01")
  void reasonIsTrimmed() {
    assertThat(CancellationRequest.validReason("  family moved ")).isEqualTo("family moved");
  }

  @Test
  @Tag("AC-S2-F14-004-01")
  void missingOrBlankReasonIsRequired() {
    for (String raw : new String[] {null, "", "   ", "\t\n"}) {
      assertInvalid(raw, "REQUIRED");
    }
  }

  @Test
  @Tag("AC-S2-F14-004-01")
  void reasonCountsCodePointsNotCharsUpToOneThousand() {
    String emoji = "😀";
    assertThat(CancellationRequest.validReason(emoji.repeat(1000))).hasSize(2000);
    assertInvalid(emoji.repeat(1001), "TOO_LONG");
    assertThat(CancellationRequest.validReason(" " + "a".repeat(1000) + " ")).hasSize(1000);
    assertInvalid("a".repeat(1001), "TOO_LONG");
  }

  @Test
  @Tag("AC-S2-F14-004-01")
  void submitMakesAPendingRequestWithTheTrimmedReason() {
    UUID id = UUID.randomUUID();
    CancellationRequest request = CancellationRequest.submit(id, ASSIGNMENT, " moved ", T);
    assertThat(request.id()).isEqualTo(id);
    assertThat(request.assignmentId()).isEqualTo(ASSIGNMENT);
    assertThat(request.reason()).isEqualTo("moved");
    assertThat(request.status()).isEqualTo(CancellationRequestStatus.PENDING);
    assertThat(request.submittedAt()).isEqualTo(T);
    assertThat(request.withdrawnAt()).isNull();
    assertThat(request.decidedAt()).isNull();
    assertThat(request.decidedBy()).isNull();
  }

  @Test
  @Tag("AC-S2-F14-004-01")
  void submitAppliesTheReasonRule() {
    assertThatThrownBy(() -> CancellationRequest.submit(UUID.randomUUID(), ASSIGNMENT, " ", T))
        .isInstanceOf(DomainException.class);
  }

  @Test
  @Tag("AC-S2-F14-004-03")
  void withdrawFromPendingKeepsTheRequestWithItsTime() {
    CancellationRequest pending = CancellationRequest.submit(UUID.randomUUID(), ASSIGNMENT, "x", T);
    Instant later = T.plusSeconds(30);
    CancellationRequest withdrawn = pending.withdraw(later);
    assertThat(withdrawn.status()).isEqualTo(CancellationRequestStatus.WITHDRAWN);
    assertThat(withdrawn.withdrawnAt()).isEqualTo(later);
    assertThat(withdrawn.id()).isEqualTo(pending.id());
    assertThat(withdrawn.reason()).isEqualTo("x");
    assertThat(withdrawn.submittedAt()).isEqualTo(T);
  }

  @Test
  @Tag("AC-S2-F14-004-03")
  void withdrawFromAnyOtherStateIsAConflict() {
    for (CancellationRequestStatus status :
        new CancellationRequestStatus[] {
          CancellationRequestStatus.WITHDRAWN,
          CancellationRequestStatus.APPROVED,
          CancellationRequestStatus.REJECTED
        }) {
      CancellationRequest request =
          new CancellationRequest(
              UUID.randomUUID(), ASSIGNMENT, "x", status, T, null, null, null, null);
      assertThatThrownBy(() -> request.withdraw(T))
          .isInstanceOfSatisfying(
              DomainException.class,
              e -> {
                assertThat(e.kind()).isEqualTo(ErrorKind.CONFLICT);
                assertThat(e.code()).isEqualTo("CANCELLATION_REQUEST_STATE_CONFLICT");
              });
    }
  }

  private static void assertInvalid(String raw, String code) {
    assertThatThrownBy(() -> CancellationRequest.validReason(raw))
        .isInstanceOfSatisfying(
            DomainException.class,
            e -> {
              assertThat(e.kind()).isEqualTo(ErrorKind.VALIDATION_FAILED);
              assertThat(e.details()).hasSize(1);
              assertThat(e.details().getFirst().field()).isEqualTo("reason");
              assertThat(e.details().getFirst().code()).isEqualTo(code);
            });
  }
}
