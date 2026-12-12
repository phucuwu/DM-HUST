package vn.edu.hust.dmhust.modules.finance.application.metering;

import static org.assertj.core.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.*;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;

class ReplacementEvidenceDecoderTest {
  private static final UUID OLD = UUID.fromString("00000000-0000-0000-0000-000000000001");
  private static final UUID NEXT = UUID.fromString("00000000-0000-0000-0000-000000000002");
  private static final Instant AT = Instant.parse("2026-12-05T00:00:00Z");
  private final ReplacementEvidenceDecoder decoder =
      new ReplacementEvidenceDecoder(JsonMapper.builder().build());

  private FinanceEvidence evidence(String mediaType, String content) {
    return FinanceEvidence.create(
        UUID.randomUUID(),
        FinanceEvidence.Kind.REPLACEMENT,
        mediaType,
        content.getBytes(StandardCharsets.UTF_8),
        UUID.randomUUID(),
        AT);
  }

  private String json() {
    return """
    {"version":"v1","oldMeterId":"%s","newMeterId":"%s",
     "effectiveBoundary":"2026-12-05T00:00:00Z",
     "observations":[
       {"meterId":"%s","observedAt":"2026-12-05T00:00:00Z","registerValue":"450.25","unit":"kWh"},
       {"meterId":"%s","observedAt":"2026-12-05T00:00:00Z","registerValue":"10.00","unit":"kWh"}],
     "reason":"Faulty display replaced"}
    """
        .formatted(OLD, NEXT, OLD, NEXT);
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-06")
  void acceptsTwoActualBoundaryObservationsInStrictJsonOrCsv() {
    var proof = decoder.decode(evidence("application/json", json())).orElseThrow();
    assertThat(proof.oldMeterId()).isEqualTo(OLD);
    assertThat(proof.newMeterId()).isEqualTo(NEXT);
    assertThat(proof.boundary()).isEqualTo(AT);
    assertThat(proof.oldFinal()).isEqualByComparingTo("450.25");
    assertThat(proof.newOpening()).isEqualByComparingTo("10.00");
    var csv =
        "version,oldMeterId,newMeterId,effectiveBoundary,oldFinalObservedAt,oldFinalRegisterValue,oldFinalUnit,newOpeningObservedAt,newOpeningRegisterValue,newOpeningUnit,reason\n"
            + "v1,%s,%s,2026-12-05T00:00:00Z,2026-12-05T00:00:00Z,450.25,kWh,2026-12-05T00:00:00Z,10.00,kWh,Faulty display replaced\n"
                .formatted(OLD, NEXT);
    assertThat(decoder.decode(evidence("text/csv", csv)).orElseThrow().oldFinal())
        .isEqualByComparingTo("450.25");
  }

  @Test
  @Tag("AC-S2-F15-002-06")
  void rejectsMetadataOnlyDuplicateFieldsWrongMeterAndBoundaryWithoutDefaultingToVerified() {
    assertThat(decoder.decode(evidence("text/plain", "replacement=true"))).isEmpty();
    assertThat(
            decoder.decode(
                evidence(
                    "application/json",
                    json().replace("\"version\":\"v1\"", "\"version\":\"v1\",\"version\":\"v1\""))))
        .isEmpty();
    assertThat(
            decoder.decode(
                evidence(
                    "application/json",
                    json().replaceFirst(OLD.toString(), UUID.randomUUID().toString()))))
        .isEmpty();
    assertThat(
            decoder.decode(
                evidence(
                    "application/json",
                    json().replace("2026-12-05T00:00:00Z", "2026-12-05T00:01:00Z"))))
        .isNotEmpty();
    assertThat(
            decoder.decode(
                evidence(
                    "application/json",
                    json().replaceFirst("2026-12-05T00:00:00Z", "2026-12-05T00:01:00Z"))))
        .isEmpty();
  }
}
