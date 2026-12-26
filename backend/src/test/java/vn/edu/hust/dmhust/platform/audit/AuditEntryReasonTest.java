package vn.edu.hust.dmhust.platform.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Codex review of PR #155 (P2): the audit reason limit counts Unicode code points, as the handlers
 * that accept a 500-character reason do, so a reason with a supplementary character that a handler
 * accepted never rolls its write back.
 */
class AuditEntryReasonTest {

  private static final String EMOJI = "\uD83D\uDE00";

  @Test
  @Tag("AC-S2-F12-012-02")
  void fiveHundredCodePointsWithASupplementaryCharacterAreAccepted() {
    String reason = "a".repeat(AuditEntry.MAX_REASON - 1) + EMOJI;
    assertThat(reason.length()).isEqualTo(AuditEntry.MAX_REASON + 1);

    assertThat(entry().withReason(reason).reason()).isEqualTo(reason);
  }

  @Test
  @Tag("AC-S2-F12-012-02")
  void fiveHundredAndOneCodePointsAreRefused() {
    String reason = "a".repeat(AuditEntry.MAX_REASON) + EMOJI;

    assertThatThrownBy(() -> entry().withReason(reason))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /**
   * Finance amendment and correction reasons are up to 1000 code points (PR #160); the shared audit
   * keeps them whole. Each owner still enforces its own, possibly shorter, operator limit.
   */
  @Test
  @Tag("AC-S2-F12-012-02")
  void aThousandCodePointReasonIsKeptWholeAndOneMoreIsRefused() {
    String thousand = "\u1ea0".repeat(1000);

    assertThat(entry().withReason(thousand).reason()).isEqualTo(thousand);
    assertThatThrownBy(() -> entry().withReason(thousand + "x"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private static AuditEntry entry() {
    return AuditEntry.byUser(
        UUID.randomUUID(), "PROFILE_REJECTED", "STUDENT_PROFILE", "target", Map.of(), Map.of());
  }
}
