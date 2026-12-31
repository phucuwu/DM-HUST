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

  @Test
  @Tag("AC-S2-F15-002-02")
  void validatesUtf8BoundariesAndSurrogateOverlongAndTruncatedSequences() {
    var validSequences =
        java.util.List.of(
            new byte[] {0x00, 0x41, 0x7F},
            new byte[] {(byte) 0xC2, (byte) 0x80},
            new byte[] {(byte) 0xDF, (byte) 0xBF},
            new byte[] {(byte) 0xE0, (byte) 0xA0, (byte) 0x80},
            new byte[] {(byte) 0xED, (byte) 0x9F, (byte) 0xBF},
            new byte[] {(byte) 0xEE, (byte) 0x80, (byte) 0x80},
            new byte[] {(byte) 0xEF, (byte) 0xBF, (byte) 0xBF},
            new byte[] {(byte) 0xF0, (byte) 0x90, (byte) 0x80, (byte) 0x80},
            new byte[] {(byte) 0xF4, (byte) 0x8F, (byte) 0xBF, (byte) 0xBF},
            "Tiếng Việt 😀".getBytes(StandardCharsets.UTF_8));
    for (byte[] valid : validSequences) {
      var evidence = create(valid, "text/plain");
      assertThat(evidence.content()).containsExactly(valid);
      try (var stream = evidence.openContent()) {
        assertThat(stream.readAllBytes()).containsExactly(valid);
      } catch (java.io.IOException e) {
        throw new java.io.UncheckedIOException(e);
      }
    }

    var invalidSequences =
        java.util.List.of(
            new byte[] {(byte) 0x80},
            new byte[] {(byte) 0xBF},
            new byte[] {(byte) 0xC0, (byte) 0xAF},
            new byte[] {(byte) 0xC1, (byte) 0xBF},
            new byte[] {(byte) 0xC2},
            new byte[] {(byte) 0xC2, 0x41},
            new byte[] {(byte) 0xE0, (byte) 0x80, (byte) 0xAF},
            new byte[] {(byte) 0xE0, (byte) 0x9F, (byte) 0xBF},
            new byte[] {(byte) 0xED, (byte) 0xA0, (byte) 0x80},
            new byte[] {(byte) 0xED, (byte) 0xBF, (byte) 0xBF},
            new byte[] {(byte) 0xE2, (byte) 0x82},
            new byte[] {(byte) 0xE2, 0x41, (byte) 0xAC},
            new byte[] {(byte) 0xE2, (byte) 0x82, 0x41},
            new byte[] {(byte) 0xF0, (byte) 0x80, (byte) 0x80, (byte) 0xAF},
            new byte[] {(byte) 0xF0, (byte) 0x8F, (byte) 0xBF, (byte) 0xBF},
            new byte[] {(byte) 0xF4, (byte) 0x90, (byte) 0x80, (byte) 0x80},
            new byte[] {(byte) 0xF5, (byte) 0x80, (byte) 0x80, (byte) 0x80},
            new byte[] {(byte) 0xFF},
            new byte[] {(byte) 0xF0, (byte) 0x9F, (byte) 0x98},
            new byte[] {(byte) 0xF0, 0x41, (byte) 0x98, (byte) 0x80},
            new byte[] {(byte) 0xF0, (byte) 0x9F, 0x41, (byte) 0x80},
            new byte[] {(byte) 0xF0, (byte) 0x9F, (byte) 0x98, 0x41});
    for (byte[] invalid : invalidSequences) {
      assertThatIllegalArgumentException()
          .as("bytes=" + java.util.HexFormat.of().formatHex(invalid))
          .isThrownBy(() -> create(invalid, "text/plain"));
    }
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void contentReadEnforcesBoundsWithOrWithoutContentLengthHint() {
    byte[] body = "hello".getBytes(StandardCharsets.UTF_8);
    var exact = FinanceEvidence.Content.read(new java.io.ByteArrayInputStream(body), body.length);
    var evidence =
        FinanceEvidence.create(
            UUID.randomUUID(),
            FinanceEvidence.Kind.READING_SOURCE,
            "text/plain",
            exact,
            UUID.randomUUID(),
            Instant.parse("2026-01-01T00:00:00Z"));
    assertThat(evidence.content()).containsExactly(body);

    var oversizedHint =
        FinanceEvidence.Content.read(new java.io.ByteArrayInputStream(body), body.length + 10);
    assertThat(
            FinanceEvidence.create(
                    UUID.randomUUID(),
                    FinanceEvidence.Kind.READING_SOURCE,
                    "text/plain",
                    oversizedHint,
                    UUID.randomUUID(),
                    Instant.parse("2026-01-01T00:00:00Z"))
                .content())
        .containsExactly(body);

    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            FinanceEvidence.Content.read(new java.io.ByteArrayInputStream(body), body.length - 1));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> FinanceEvidence.Content.read(new java.io.ByteArrayInputStream(body), 0));
    assertThatIllegalArgumentException()
        .isThrownBy(
            () -> FinanceEvidence.Content.read(new java.io.ByteArrayInputStream(body), 5242881));
    assertThatIllegalArgumentException()
        .isThrownBy(
            () -> FinanceEvidence.Content.read(new java.io.ByteArrayInputStream(new byte[0]), 10));
  }
}
