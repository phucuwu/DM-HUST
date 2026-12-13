package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class FinanceEvidenceTest {
  private FinanceEvidence create(byte[] body, String type) {
    return FinanceEvidence.create(
        UUID.randomUUID(),
        FinanceEvidence.Kind.READING_SOURCE,
        type,
        body,
        UUID.randomUUID(),
        Instant.parse("2026-01-01T00:00:00Z"));
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void digestAndStoredBytesDescribeTheSameDefensivelyCopiedSource() {
    byte[] body = "abc".getBytes(StandardCharsets.UTF_8);
    var evidence = create(body, "text/csv");
    body[0] = 'z';
    assertThat(evidence.sha256())
        .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    assertThat(evidence.content()).isEqualTo("abc".getBytes(StandardCharsets.UTF_8));
    var returned = evidence.content();
    returned[0] = 'z';
    assertThat(evidence.content()[0]).isEqualTo((byte) 'a');
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void rejectsEmptyOversizedUnsupportedAndMalformedUtf8Evidence() {
    assertThatIllegalArgumentException().isThrownBy(() -> create(new byte[0], "text/plain"));
    assertThatIllegalArgumentException().isThrownBy(() -> create(new byte[5242881], "text/plain"));
    assertThatIllegalArgumentException().isThrownBy(() -> create(new byte[] {1}, "text/html"));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> create(new byte[] {(byte) 0xc3, 0x28}, "application/json"));
  }
}
