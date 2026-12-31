package vn.edu.hust.dmhust.modules.finance.application.metering;

import java.nio.charset.StandardCharsets;
import java.util.*;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingBatchPolicy.SourceRow;

/** Exact whole-source validation for the manual JSON reading rows. */
public final class ManualReadingSourceValidation {
  private static final List<String> FIELDS =
      List.of("meterId", "observedAt", "registerValue", "unit", "evidenceReference");
  private final ObjectReader reader;

  public ManualReadingSourceValidation(ObjectMapper json) {
    reader =
        json.readerFor(JsonNode.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-03 AC-S2-F15-002-04
  public ReadingImportValidation.Result validate(FinanceEvidence source) {
    if (source.kind() != FinanceEvidence.Kind.READING_SOURCE
        || !source.mediaType().equals("application/json"))
      throw new IllegalArgumentException("A complete retained JSON reading source is required");
    var text = new String(source.content(), StandardCharsets.UTF_8);
    if (text.startsWith("\uFEFF")) text = text.substring(1);
    JsonNode root;
    try {
      root = reader.readValue(text);
    } catch (JacksonException invalid) {
      return invalid("JSON_SYNTAX");
    }
    if (root == null || !root.isArray() || root.isEmpty()) return invalid("JSON_SOURCE_SHAPE");
    if (root.size() > 500) return invalid("MANUAL_ROW_LIMIT");
    var rows = new ArrayList<MeterReadingCsvParser.Row>();
    var problems = new ArrayList<MeterReadingCsvParser.Problem>();
    for (int index = 0; index < root.size(); index++) {
      var row = root.get(index);
      if (!row.isObject() || !new HashSet<>(row.propertyNames()).equals(Set.copyOf(FIELDS))) {
        problems.add(new MeterReadingCsvParser.Problem(index, "_row", "ROW_FIELDS_INVALID"));
        continue;
      }
      var fields = new ArrayList<String>();
      boolean typed = true;
      for (var field : FIELDS) {
        if (!row.get(field).isString()) {
          problems.add(new MeterReadingCsvParser.Problem(index, field, "FIELD_TYPE_INVALID"));
          typed = false;
        } else fields.add(row.get(field).stringValue());
      }
      if (!typed) continue;
      var parsed = MeterReadingCsvParser.parseRow(fields, index, problems);
      if (parsed != null) rows.add(parsed);
    }
    boolean ready = problems.isEmpty();
    return new ReadingImportValidation()
        .validateParsed(
            new MeterReadingCsvParser.Result(
                ready, ready ? rows : List.of(), problems, rows, root.size()));
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02
  public ReadingImportValidation.Result validateMatching(
      FinanceEvidence source, List<SourceRow> submitted) {
    var input = List.copyOf(submitted);
    if (input.isEmpty() || input.size() > 500)
      throw new IllegalArgumentException("Invalid manual row count");
    var result = validate(source);
    if (!result.report().isEmpty() && result.report().size() != input.size()) throw mismatch();
    if (!result.ready()) return result;
    if (result.sourceRows().size() != input.size()) throw mismatch();
    for (int i = 0; i < input.size(); i++) {
      var actual = result.sourceRows().get(i);
      var proposed = input.get(i);
      if (!actual.meterId().equals(proposed.reading().meterId())
          || !actual.observedAt().equals(proposed.reading().observedAt())
          || actual.value().compareTo(proposed.reading().value()) != 0
          || !actual.unit().equals(proposed.reading().unit())
          || !actual.evidenceReference().equals(proposed.evidenceReference())) throw mismatch();
    }
    return result;
  }

  private IllegalArgumentException mismatch() {
    return new IllegalArgumentException("MANUAL_SOURCE_MISMATCH");
  }

  private ReadingImportValidation.Result invalid(String code) {
    return new ReadingImportValidation.Result(
        false,
        List.of(),
        List.of(),
        List.of(new MeterReadingCsvParser.Problem(-1, "_file", code)),
        List.of(),
        List.of());
  }
}
