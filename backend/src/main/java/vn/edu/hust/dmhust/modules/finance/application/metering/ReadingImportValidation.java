package vn.edu.hust.dmhust.modules.finance.application.metering;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import vn.edu.hust.dmhust.modules.finance.domain.MeterReadingPolicy;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingImport;

/** Validates all source rows. Diagnostic reports never authorize acceptance of a partial file. */
public final class ReadingImportValidation {
  /** {@code diagnosticRows}: every well-formed row, also of a file that is not ready. */
  public record Result(
      boolean ready,
      List<MeterReadingCsvParser.Row> sourceRows,
      List<MeterReadingPolicy.Reading> uniqueReadings,
      List<MeterReadingCsvParser.Problem> problems,
      List<ReadingImport.RowReport> report,
      List<MeterReadingCsvParser.Row> diagnosticRows) {
    public Result {
      sourceRows = List.copyOf(sourceRows);
      uniqueReadings = List.copyOf(uniqueReadings);
      problems = List.copyOf(problems);
      report = List.copyOf(report);
      diagnosticRows = List.copyOf(diagnosticRows);
    }
  }

  private record Key(UUID meter, java.time.Instant observedAt) {}

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-03 AC-S2-F15-002-04
  public Result validate(InputStream source) throws IOException {
    return validateParsed(new MeterReadingCsvParser().parse(source));
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-03 AC-S2-F15-002-04
  Result validateParsed(MeterReadingCsvParser.Result parsed) {
    var problems = new ArrayList<>(parsed.problems());
    var diagnostics = parsed.diagnosticRows();
    var readings =
        diagnostics.stream()
            .map(r ->
                new MeterReadingPolicy.Reading(r.meterId(), r.observedAt(), r.value(), r.unit()))
            .toList();
    var checked = readings.isEmpty() ? null : new MeterReadingPolicy().validate(readings);
    if (checked != null)
      for (int at : checked.conflictingRows())
        problems.add(
            new MeterReadingCsvParser.Problem(
                diagnostics.get(at).index(), "_row", "READING_CONFLICT"));
    var reports = report(parsed.totalRows(), diagnostics, problems);
    boolean ready = parsed.ready() && checked != null && checked.ready();
    return new Result(
        ready,
        parsed.rows(),
        ready ? checked.readings() : List.of(),
        problems,
        reports,
        diagnostics);
  }

  private List<ReadingImport.RowReport> report(
      int count,
      List<MeterReadingCsvParser.Row> diagnostics,
      List<MeterReadingCsvParser.Problem> problems) {
    var exceptions = new HashMap<Integer, List<String>>();
    for (var problem : problems)
      exceptions
          .computeIfAbsent(problem.rowIndex(), ignored -> new ArrayList<>())
          .add(problem.code());
    var byIndex = new HashMap<Integer, MeterReadingCsvParser.Row>();
    for (var row : diagnostics) byIndex.put(row.index(), row);
    var seen = new HashSet<Key>();
    var result = new ArrayList<ReadingImport.RowReport>();
    for (int i = 0; i < count; i++) {
      var error = exceptions.get(i);
      if (error != null) {
        result.add(
            new ReadingImport.RowReport(
                i, ReadingImport.Status.EXCEPTION, String.join(",", error)));
        continue;
      }
      var row = byIndex.get(i);
      if (row == null) throw new IllegalStateException("Missing parsed row diagnostic");
      boolean first = seen.add(new Key(row.meterId(), row.observedAt()));
      result.add(
          new ReadingImport.RowReport(
              i, first ? ReadingImport.Status.VALID : ReadingImport.Status.DUPLICATE, null));
    }
    return List.copyOf(result);
  }
}
