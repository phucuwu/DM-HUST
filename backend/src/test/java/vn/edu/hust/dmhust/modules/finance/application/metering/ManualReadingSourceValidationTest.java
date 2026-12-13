package vn.edu.hust.dmhust.modules.finance.application.metering;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingBatchPolicy.SourceRow;

class ManualReadingSourceValidationTest {
  private final UUID meter = UUID.randomUUID(), evidence = UUID.randomUUID();
  private final ManualReadingSourceValidation validation =
      new ManualReadingSourceValidation(JsonMapper.builder().build());

  private String row(String value) {
    return """
    {"meterId":"%s","observedAt":"2026-12-01T00:00:00Z","registerValue":%s,"unit":"m3","evidenceReference":"%s"}
    """
        .formatted(meter, value, evidence);
  }

  private FinanceEvidence file(String text) {
    return FinanceEvidence.create(
        UUID.randomUUID(),
        FinanceEvidence.Kind.READING_SOURCE,
        "application/json",
        text.getBytes(StandardCharsets.UTF_8),
        UUID.randomUUID(),
        Instant.EPOCH);
  }

  private SourceRow typed(String value) {
    return new SourceRow(
        new MeterReadingPolicy.Reading(
            meter, Instant.parse("2026-12-01T00:00:00Z"), new BigDecimal(value), "m3"),
        evidence);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-03")
  void preservesAllFiveHundredRowsAndAcceptsOnlyTheCompleteEquivalentTypedSource() {
    var source = file("[" + String.join(",", Collections.nCopies(500, row("\"1.000\""))) + "]");
    var result = validation.validateMatching(source, Collections.nCopies(500, typed("1")));
    assertThat(result.ready()).isTrue();
    assertThat(result.report()).hasSize(500);
    assertThat(result.uniqueReadings()).hasSize(1);
    assertThat(result.report().getLast().status()).isEqualTo(ReadingImport.Status.DUPLICATE);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> validation.validateMatching(source, List.of(typed("1"))));
    assertThatIllegalArgumentException()
        .isThrownBy(
            () -> validation.validateMatching(file("[" + row("\"1\"") + "]"), List.of(typed("2"))));
    var later =
        new SourceRow(
            new MeterReadingPolicy.Reading(
                meter, Instant.parse("2026-12-01T00:01:00Z"), new BigDecimal("2"), "m3"),
            evidence);
    var ordered =
        file("[" + row("\"1\"") + "," + row("\"2\"").replace("00:00:00Z", "00:01:00Z") + "]");
    assertThat(validation.validateMatching(ordered, List.of(typed("1"), later)).ready()).isTrue();
    assertThatIllegalArgumentException()
        .isThrownBy(() -> validation.validateMatching(ordered, List.of(later, typed("1"))));
    var differentEvidence = new SourceRow(typed("1").reading(), UUID.randomUUID());
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            validation.validateMatching(
                file("[" + row("\"1\"") + "]"), List.of(differentEvidence)));
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-04")
  void invalidLastRowOrConflictingValueWithholdsTheWholeSourceAndKeepsEveryDiagnostic() {
    var invalid = validation.validate(file("[" + row("\"1\"") + "," + row("1") + "]"));
    assertThat(invalid.ready()).isFalse();
    assertThat(invalid.uniqueReadings()).isEmpty();
    assertThat(invalid.report())
        .extracting(ReadingImport.RowReport::status)
        .containsExactly(ReadingImport.Status.VALID, ReadingImport.Status.EXCEPTION);
    var conflict = validation.validate(file("[" + row("\"1\"") + "," + row("\"2\"") + "]"));
    assertThat(conflict.ready()).isFalse();
    assertThat(conflict.uniqueReadings()).isEmpty();
    assertThat(conflict.report())
        .allSatisfy(r -> assertThat(r.status()).isEqualTo(ReadingImport.Status.EXCEPTION));
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void rejectsAmbiguousUnknownInexactAndOversizedSourcesWithoutCoercion() {
    for (String bad :
        List.of(
            "[]",
            "{}",
            "[" + row("\"1\"").replace("\"meterId\":", "\"extra\":null,\"meterId\":") + "]",
            "[" + row("\"1\"").replace("\"unit\":\"m3\"", "\"unit\":\"m3\",\"unit\":\"m3\"") + "]",
            "[" + row("\"1e3\"") + "]",
            "[" + row("\"1.0000001\"") + "]",
            "[" + row("\"1\"").replace("00:00:00Z", "00:00:00") + "]",
            "[" + row("\"1\"") + "][]",
            "[" + String.join(",", Collections.nCopies(501, row("\"1\""))) + "]")) {
      var result = validation.validate(file(bad));
      assertThat(result.ready()).isFalse();
      assertThat(result.uniqueReadings()).isEmpty();
    }
  }
}
