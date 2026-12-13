package vn.edu.hust.dmhust.modules.finance.application.metering;

import static org.assertj.core.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;

class RolloverEvidenceDecoderTest {
  private final UUID meter = UUID.randomUUID();
  private final RolloverEvidenceDecoder decoder =
      new RolloverEvidenceDecoder(JsonMapper.builder().build());

  private String document() {
    return """
    {"version":"v1","meterId":"%s","registerLimit":"100","cycleCount":1,
    "observations":[{"observedAt":"2026-12-01T00:00:00Z","registerValue":"99"},
    {"observedAt":"2026-12-01T01:00:00Z","registerValue":"2"}],"reason":"Observed crossing"}
    """
        .formatted(meter);
  }

  private FinanceEvidence file(String media, String text, FinanceEvidence.Kind kind) {
    return FinanceEvidence.create(
        UUID.randomUUID(),
        kind,
        media,
        text.getBytes(StandardCharsets.UTF_8),
        UUID.randomUUID(),
        Instant.EPOCH);
  }

  @Test
  @Tag("AC-S2-F15-002-06")
  void decodesExactJsonAndCsvWithoutGuessingARegisterLimitOrCycle() {
    var json =
        decoder
            .decode(file("application/json", document(), FinanceEvidence.Kind.ROLLOVER))
            .orElseThrow();
    assertThat(json.meterId()).isEqualTo(meter);
    assertThat(json.registerLimit()).isEqualByComparingTo("100");
    assertThat(json.opening()).isEqualByComparingTo("99");
    var csv =
        "version,meterId,registerLimit,openingObservedAt,openingRegisterValue,closingObservedAt,closingRegisterValue,cycleCount,reason\n"
            + "v1,"
            + meter
            + ",100,2026-12-01T00:00:00Z,99,2026-12-01T01:00:00Z,2,1,Observed crossing\n";
    assertThat(decoder.decode(file("text/csv", csv, FinanceEvidence.Kind.ROLLOVER))).isPresent();
    assertThat(decoder.decode(file("text/plain", document(), FinanceEvidence.Kind.ROLLOVER)))
        .isPresent();
  }

  @Test
  @Tag("AC-S2-F15-002-06")
  void rejectsAmbiguousMissingWrongPurposeAndInexactProof() {
    for (String invalid :
        new String[] {
          document().replace("\"cycleCount\":1", "\"cycleCount\":2"),
          document().replace("\"cycleCount\":1", "\"cycleCount\":18446744073709551617"),
          document().replace("\"99\"", "\"100\""),
          document().replace("\"registerLimit\":\"100\",", ""),
          document().replace("\"100\"", "100"),
          document().replace("\"version\":\"v1\"", "\"version\":\"v1\",\"version\":\"v1\""),
          document().replace("00:00:00Z", "00:00:00"),
          document().replace("\"99\"", "\"99.0000001\""),
          document() + "{}",
          document().replace("\"reason\":\"Observed crossing\"", "\"reason\":\"\"")
        }) {
      assertThat(decoder.decode(file("application/json", invalid, FinanceEvidence.Kind.ROLLOVER)))
          .isEmpty();
    }
    assertThat(
            decoder.decode(
                file("application/json", document(), FinanceEvidence.Kind.READING_SOURCE)))
        .isEmpty();
  }
}
