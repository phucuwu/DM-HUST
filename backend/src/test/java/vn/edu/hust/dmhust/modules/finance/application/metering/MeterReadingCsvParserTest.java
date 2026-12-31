package vn.edu.hust.dmhust.modules.finance.application.metering;

import static org.assertj.core.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class MeterReadingCsvParserTest {
  @Test
  @Tag("AC-S2-F15-002-02")
  void impossibleCalendarDateRemainsARowProblem() throws Exception {
    var result = parse(HEADER + ROW.replace("2026-12-01", "2026-02-30"));
    assertThat(result.ready()).isFalse();
    assertThat(result.problems())
        .anyMatch(p -> p.field().equals("observedAt") && p.code().equals("TIMESTAMP_INVALID"));
  }

  private static final String HEADER =
      "meterId,observedAt,registerValue,unit,evidenceReference\r\n";
  private static final String ROW =
      "00000000-0000-0000-0000-000000000001,2026-12-01T00:00:00+07:00,125.125,kWh,00000000-0000-0000-0000-000000000002";

  private MeterReadingCsvParser.Result parse(String value) throws Exception {
    return new MeterReadingCsvParser()
        .parse(new ByteArrayInputStream(value.getBytes(StandardCharsets.UTF_8)));
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void acceptsBomQuotedFieldsAndPreservesActualObservationAndEvidence() throws Exception {
    var result = parse("\uFEFF" + HEADER + ROW.replace("125.125", "\"125.125\"") + "\r\n");
    assertThat(result.ready()).isTrue();
    assertThat(result.rows()).hasSize(1);
    assertThat(result.rows().getFirst().index()).isZero();
    assertThat(result.rows().getFirst().observedAt().toString()).isEqualTo("2026-11-30T17:00:00Z");
    assertThat(result.rows().getFirst().value()).isEqualByComparingTo("125.125");
    assertThat(result.rows().getFirst().evidenceReference().toString()).endsWith("000000000002");
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void invalidLastRowRejectsWholeFileWithZeroBasedLogicalIndex() throws Exception {
    var result = parse(HEADER + ROW + "\r\n" + ROW.replace("125.125", "1e3"));
    assertThat(result.ready()).isFalse();
    assertThat(result.rows()).isEmpty();
    assertThat(result.problems())
        .anyMatch(p -> p.rowIndex() == 1 && p.field().equals("registerValue"));
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void malformedUtf8OrUnknownHeaderCannotBeAccepted() throws Exception {
    var invalid =
        new MeterReadingCsvParser().parse(new ByteArrayInputStream(new byte[] {(byte) 0xc3, 0x28}));
    assertThat(invalid.ready()).isFalse();
    assertThat(invalid.rows()).isEmpty();
    assertThat(parse(HEADER.replace("unit", "wrong") + ROW).ready()).isFalse();
    assertThat(parse(HEADER).ready()).isFalse();
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void boundsInputBeforeAllocatingAnUnboundedSource() throws Exception {
    var result = new MeterReadingCsvParser().parse(new ByteArrayInputStream(new byte[5242881]));
    assertThat(result.ready()).isFalse();
    assertThat(result.rows()).isEmpty();
    assertThat(parse(HEADER + (ROW + "\n").repeat(50001)).ready()).isFalse();
    assertThat(parse(HEADER + "\n".repeat(50001)).problems())
        .anyMatch(problem -> problem.code().equals("ROW_LIMIT"));
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void rejectsBrokenQuotesExtraColumnsAndOverPrecision() throws Exception {
    assertThat(parse(HEADER + ROW.replace("125.125", "\"125.125")).ready()).isFalse();
    assertThat(parse(HEADER + ROW + ",extra").ready()).isFalse();
    assertThat(parse(HEADER + ROW.replace("125.125", "1.0000001")).ready()).isFalse();
    assertThat(parse(HEADER + ROW.replace("00:00:00+07:00", "00:00:00.0000001+07:00")).ready())
        .isFalse();
    assertThat(
            parse(HEADER + ROW.replace("00000000-0000-0000-0000-000000000001", "1-1-1-1-1"))
                .ready())
        .isFalse();
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void wideRowKeepsOneOverflowMarkerAndPreservesLogicalIndexes() throws Exception {
    String wide = ROW + ",ignored," + "x,".repeat(100000) + "\"a\"\"b\r\nc\"";
    var fields = MeterReadingCsvParser.records(wide, 5).getFirst();
    assertThat(fields).hasSize(6).last().isEqualTo("");

    var result = parse(HEADER + ROW + "\n" + wide + "\r\n" + ROW + "\n" + ROW + ",");
    assertThat(result.rows()).isEmpty();
    assertThat(result.totalRows()).isEqualTo(4);
    assertThat(result.diagnosticRows())
        .extracting(MeterReadingCsvParser.Row::index)
        .containsExactly(0, 2);
    assertThat(result.problems())
        .containsExactly(
            new MeterReadingCsvParser.Problem(1, "_row", "COLUMN_COUNT"),
            new MeterReadingCsvParser.Problem(3, "_row", "COLUMN_COUNT"));
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void onlyReadingImportsDiscardColumnsFromWiderEvidenceRecords() throws Exception {
    // Rollover and replacement evidence use nine and eleven columns respectively.
    for (int width : new int[] {9, 11}) {
      String row = "value,".repeat(width - 1) + "\"meter, \"\"A\"\"\"";
      var fields = MeterReadingCsvParser.records(row).getFirst();
      assertThat(fields).hasSize(width).last().isEqualTo("meter, \"A\"");
      assertThat(parse(HEADER + row).problems())
          .containsExactly(new MeterReadingCsvParser.Problem(0, "_row", "COLUMN_COUNT"));
    }
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void fileErrorsTakePrecedenceOverExcessColumns() throws Exception {
    String wideHeader = HEADER.stripTrailing() + ",extra,more\n";
    assertThat(parse(wideHeader + ROW).problems())
        .containsExactly(new MeterReadingCsvParser.Problem(-1, "_file", "HEADER_INVALID"));
    for (String tail : new String[] {"\"open", "\"closed\"x", "x\"", "x\r"}) {
      var result = parse(HEADER + ROW + "\n" + ROW + ",extra," + tail);
      assertThat(result.problems())
          .containsExactly(new MeterReadingCsvParser.Problem(-1, "_file", "CSV_SYNTAX"));
      assertThat(result.diagnosticRows()).isEmpty();
      assertThat(result.totalRows()).isZero();
      assertThat(parse(wideHeader + ROW + ",extra," + tail).problems())
          .containsExactly(new MeterReadingCsvParser.Problem(-1, "_file", "CSV_SYNTAX"));
    }
    assertThat(parse(HEADER + ROW + ",extra,more\n" + "\n".repeat(50000)).problems())
        .containsExactly(new MeterReadingCsvParser.Problem(-1, "_file", "ROW_LIMIT"));
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void quotedLineBreakCountsAsOneLogicalRowAndEscapedQuoteIsParsed() throws Exception {
    var result = parse(HEADER + ROW.replace("kWh", "\"k\r\nWh\"") + "\r\n" + ROW);
    assertThat(result.ready()).isFalse();
    assertThat(result.problems()).allMatch(p -> p.rowIndex() == 0);
    var escaped = parse(HEADER + ROW.replace("kWh", "\"k\"\"Wh\""));
    assertThat(escaped.problems()).anyMatch(p -> p.field().equals("unit"));
  }

  @Test
  @Tag("AC-S2-F15-002-03")
  @Tag("AC-S2-F15-002-04")
  void preservesAllSourceRowsForDuplicateAndConflictReconciliation() throws Exception {
    var result = parse(HEADER + ROW + "\r\n" + ROW);
    assertThat(result.ready()).isTrue();
    assertThat(result.rows()).hasSize(2);
    assertThatThrownBy(() -> result.rows().clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }
}
