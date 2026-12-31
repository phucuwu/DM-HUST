package vn.edu.hust.dmhust.modules.finance.application.metering;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.finance.domain.MeterReadingInput;

/**
 * Bounded source parsing only; meter existence, evidence access and acceptance belong to commands.
 */
public final class MeterReadingCsvParser {
  private static final int MAX_BYTES = 5242880;
  private static final int MAX_ROWS = 50000;
  private static final List<String> HEADER =
      List.of("meterId", "observedAt", "registerValue", "unit", "evidenceReference");

  public record Row(
      int index,
      UUID meterId,
      Instant observedAt,
      BigDecimal value,
      String unit,
      UUID evidenceReference) {}

  public record Problem(int rowIndex, String field, String code) {}

  public record Result(
      boolean ready,
      List<Row> rows,
      List<Problem> problems,
      List<Row> diagnosticRows,
      int totalRows) {
    public Result {
      rows = List.copyOf(rows);
      problems = List.copyOf(problems);
      diagnosticRows = List.copyOf(diagnosticRows);
    }
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-03 AC-S2-F15-002-04
  public Result parse(InputStream source) throws IOException {
    byte[] bytes = source.readNBytes(MAX_BYTES + 1);
    if (bytes.length > MAX_BYTES) return invalid("FILE_TOO_LARGE");
    String text;
    try {
      text =
          StandardCharsets.UTF_8
              .newDecoder()
              .onMalformedInput(CodingErrorAction.REPORT)
              .onUnmappableCharacter(CodingErrorAction.REPORT)
              .decode(ByteBuffer.wrap(bytes))
              .toString();
    } catch (CharacterCodingException e) {
      return invalid("UTF8_INVALID");
    }
    if (text.startsWith("\uFEFF")) text = text.substring(1);
    if (text.indexOf('\0') >= 0) return invalid("CSV_SYNTAX");
    List<List<String>> records;
    try {
      records = records(text, HEADER.size());
    } catch (InvalidCsv e) {
      return invalid(e.code);
    }
    if (records.isEmpty() || !records.getFirst().equals(HEADER)) return invalid("HEADER_INVALID");
    if (records.size() == 1) return invalid("FILE_EMPTY");
    List<Row> rows = new ArrayList<>();
    List<Problem> problems = new ArrayList<>();
    for (int index = 1; index < records.size(); index++) {
      var row = parseRow(records.get(index), index - 1, problems);
      if (row != null) rows.add(row);
    }
    return problems.isEmpty()
        ? new Result(true, rows, List.of(), rows, records.size() - 1)
        : new Result(false, List.of(), problems, rows, records.size() - 1);
  }

  private static Result invalid(String code) {
    return new Result(false, List.of(), List.of(new Problem(-1, "_file", code)), List.of(), 0);
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02
  static Row parseRow(List<String> fields, int at, List<Problem> problems) {
    if (fields.size() != HEADER.size()) {
      problems.add(new Problem(at, "_row", "COLUMN_COUNT"));
      return null;
    }
    int before = problems.size();
    UUID meter = uuid(fields.get(0), at, "meterId", problems);
    Instant observed = observed(fields.get(1), at, problems);
    BigDecimal amount = null;
    try {
      amount = MeterReadingInput.quantity(fields.get(2));
    } catch (IllegalArgumentException invalid) {
      problems.add(new Problem(at, "registerValue", "DECIMAL_INVALID"));
    }
    String unit = fields.get(3);
    if (!unit.equals("kWh") && !unit.equals("m3"))
      problems.add(new Problem(at, "unit", "UNIT_INVALID"));
    UUID evidence = uuid(fields.get(4), at, "evidenceReference", problems);
    return problems.size() == before ? new Row(at, meter, observed, amount, unit, evidence) : null;
  }

  private static UUID uuid(String value, int row, String field, List<Problem> problems) {
    try {
      return MeterReadingInput.uuid(value);
    } catch (IllegalArgumentException invalid) {
      problems.add(new Problem(row, field, "UUID_INVALID"));
      return null;
    }
  }

  private static Instant observed(String value, int row, List<Problem> problems) {
    try {
      return MeterReadingInput.observed(value);
    } catch (IllegalArgumentException invalid) {
      problems.add(new Problem(row, "observedAt", "TIMESTAMP_INVALID"));
      return null;
    }
  }

  static final class InvalidCsv extends Exception {
    private final String code;

    private InvalidCsv(String code) {
      this.code = code;
    }
  }

  private static void finishRecord(List<List<String>> records, List<String> row) throws InvalidCsv {
    records.add(List.copyOf(row));
    row.clear();
    if (records.size() > MAX_ROWS + 1) throw new InvalidCsv("ROW_LIMIT");
  }

  /**
   * RFC4180 quoting and CRLF, also accepting LF records; no whitespace trimming or broken-quote
   * recovery.
   */
  static List<List<String>> records(String text) throws InvalidCsv {
    return records(text, Integer.MAX_VALUE);
  }

  static List<List<String>> records(String text, int expectedColumns) throws InvalidCsv {
    List<List<String>> records = new ArrayList<>();
    List<String> row = new ArrayList<>();
    StringBuilder field = new StringBuilder();
    boolean quoted = false, afterQuote = false, started = false;
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      boolean keep = row.size() < expectedColumns;
      if (quoted) {
        if (c == '"') {
          quoted = false;
          afterQuote = true;
        } else if (keep) field.append(c);
        started = true;
        continue;
      }
      if (afterQuote && c == '"') {
        if (keep) field.append('"');
        quoted = true;
        afterQuote = false;
        continue;
      }
      if (c == ',' || c == '\n' || c == '\r') {
        // Keep one empty overflow field for the width check. Still scan all CSV syntax.
        if (row.size() <= expectedColumns) row.add(field.toString());
        field.setLength(0);
        started = false;
        afterQuote = false;
        if (c != ',') {
          if (c == '\r' && (i + 1 == text.length() || text.charAt(++i) != '\n'))
            throw new InvalidCsv("CSV_SYNTAX");
          finishRecord(records, row);
        }
      } else if (c == '"' && !started && !afterQuote) {
        quoted = true;
        started = true;
      } else {
        if (afterQuote || c == '"') throw new InvalidCsv("CSV_SYNTAX");
        if (keep) field.append(c);
        started = true;
      }
    }
    if (quoted) throw new InvalidCsv("CSV_SYNTAX");
    if (started || afterQuote || !row.isEmpty()) {
      if (row.size() <= expectedColumns) row.add(field.toString());
      finishRecord(records, row);
    }
    return records;
  }
}
