package vn.edu.hust.dmhust.modules.finance.application.metering;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ReadingImportValidationTest {
  private static final String HEADER = "meterId,observedAt,registerValue,unit,evidenceReference\n";
  private static final String ROW =
      "00000000-0000-0000-0000-000000000001,2026-12-01T00:00:00Z,%s,kWh,00000000-0000-0000-0000-000000000002\n";

  private ReadingImportValidation.Result validate(String input) throws Exception {
    return new ReadingImportValidation()
        .validate(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)));
  }

  @Test
  @Tag("AC-S2-F15-002-03")
  void identicalDuplicateIsCountedOnceWithoutLosingSourceEvidence() throws Exception {
    var result = validate(HEADER + ROW.formatted("1") + ROW.formatted("1.0"));
    assertThat(result.ready()).isTrue();
    assertThat(result.uniqueReadings()).hasSize(1);
    assertThat(result.sourceRows()).hasSize(2);
    assertThat(result.problems()).isEmpty();
  }

  @Test
  @Tag("AC-S2-F15-002-04")
  void conflictingDuplicateBlocksTheWholeSource() throws Exception {
    var result = validate(HEADER + ROW.formatted("1") + ROW.formatted("2"));
    assertThat(result.ready()).isFalse();
    assertThat(result.uniqueReadings()).isEmpty();
    assertThat(result.problems())
        .extracting(MeterReadingCsvParser.Problem::rowIndex)
        .containsExactly(0, 1);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void invalidFinalRowDoesNotExposePartialAcceptedData() throws Exception {
    var result = validate(HEADER + ROW.formatted("1") + ROW.formatted("1e3"));
    assertThat(result.ready()).isFalse();
    assertThat(result.uniqueReadings()).isEmpty();
    assertThat(result.problems())
        .extracting(MeterReadingCsvParser.Problem::rowIndex)
        .containsExactly(1);
  }
}
