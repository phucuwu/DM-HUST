package vn.edu.hust.dmhust.modules.finance.application.metering;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Bounded source parsing only; meter existence, evidence access and acceptance belong to commands.
 */
public final class MeterReadingCsvParser {
  private static final int MAX_BYTES = 5242880;
  private static final int MAX_ROWS = 50000;
  private static final List<String> HEADER =
      List.of("meterId", "observedAt", "registerValue", "unit", "evidenceReference");
  private static final Pattern UUID_TEXT =
      Pattern.compile(
          "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
  private static final Pattern DECIMAL =
      Pattern.compile("(?:0|[1-9][0-9]{0,11})(?:\\.[0-9]{1,6})?");
  private static final Pattern OBSERVED =
      Pattern.compile(
          "[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}(?:\\.[0-9]{1,6})?(?:Z|[+-][0-9]{2}:[0-9]{2})");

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
      records = records(text);
    } catch (InvalidCsv e) {
      return invalid(e.code);
    }
    if (records.isEmpty() || !records.getFirst().equals(HEADER)) return invalid("HEADER_INVALID");
    if (records.size() == 1) return invalid("FILE_EMPTY");
    List<Row> rows = new ArrayList<>();
    List<Problem> problems = new ArrayList<>();
    for (int index = 1; index < records.size(); index++) {
      List<String> record = records.get(index);
      int at = index - 1;
      if (record.size() != HEADER.size()) {
        problems.add(new Problem(at, "_row", "COLUMN_COUNT"));
        continue;
      }
      int before = problems.size();
      UUID meter = uuid(record.get(0), at, "meterId", problems);
      Instant observed = observed(record.get(1), at, problems);
      BigDecimal amount = null;
      if (DECIMAL.matcher(record.get(2)).matches()) amount = new BigDecimal(record.get(2));
      else problems.add(new Problem(at, "registerValue", "DECIMAL_INVALID"));
      String unit = record.get(3);
      if (!unit.equals("kWh") && !unit.equals("m3"))
        problems.add(new Problem(at, "unit", "UNIT_INVALID"));
      UUID evidence = uuid(record.get(4), at, "evidenceReference", problems);
      if (problems.size() == before) rows.add(new Row(at, meter, observed, amount, unit, evidence));
    }
    return problems.isEmpty()
        ? new Result(true, rows, List.of(), rows, records.size() - 1)
        : new Result(false, List.of(), problems, rows, records.size() - 1);
  }

  private static Result invalid(String code) {
    return new Result(false, List.of(), List.of(new Problem(-1, "_file", code)), List.of(), 0);
  }

  private static UUID uuid(String value, int row, String field, List<Problem> problems) {
    if (UUID_TEXT.matcher(value).matches()) return UUID.fromString(value);
    problems.add(new Problem(row, field, "UUID_INVALID"));
    return null;
  }

  private static Instant observed(String value, int row, List<Problem> problems) {
    if (OBSERVED.matcher(value).matches()) {
      try {
        return OffsetDateTime.parse(value).toInstant();
      } catch (DateTimeParseException ignored) {
        /* Reject rather than fabricate an observation. */
      }
    }
    problems.add(new Problem(row, "observedAt", "TIMESTAMP_INVALID"));
    return null;
  }

  private static final class InvalidCsv extends Exception {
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
  private static List<List<String>> records(String text) throws InvalidCsv {
    List<List<String>> records = new ArrayList<>();
    List<String> row = new ArrayList<>();
    StringBuilder field = new StringBuilder();
    boolean quoted = false, afterQuote = false, started = false;
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (quoted) {
        if (c == '"') {
          quoted = false;
          afterQuote = true;
        } else field.append(c);
        started = true;
        continue;
      }
      if (afterQuote && c == '"') {
        field.append('"');
        quoted = true;
        afterQuote = false;
        continue;
      }
      if (c == ',' || c == '\n' || c == '\r') {
        row.add(field.toString());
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
        field.append(c);
        started = true;
      }
    }
    if (quoted) throw new InvalidCsv("CSV_SYNTAX");
    if (started || afterQuote || !row.isEmpty()) {
      row.add(field.toString());
      finishRecord(records, row);
    }
    return records;
  }
}
