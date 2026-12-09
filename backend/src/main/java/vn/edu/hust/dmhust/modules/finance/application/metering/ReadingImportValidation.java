package vn.edu.hust.dmhust.modules.finance.application.metering;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import vn.edu.hust.dmhust.modules.finance.domain.MeterReadingPolicy;

/** Source validation only; does not accept or persist readings. */
public final class ReadingImportValidation {
  public record Result(
      boolean ready,
      List<MeterReadingCsvParser.Row> sourceRows,
      List<MeterReadingPolicy.Reading> uniqueReadings,
      List<MeterReadingCsvParser.Problem> problems) {
    public Result {
      sourceRows = List.copyOf(sourceRows);
      uniqueReadings = List.copyOf(uniqueReadings);
      problems = List.copyOf(problems);
    }
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-03 AC-S2-F15-002-04
  public Result validate(InputStream source) throws IOException {
    var parsed = new MeterReadingCsvParser().parse(source);
    if (!parsed.ready()) return new Result(false, List.of(), List.of(), parsed.problems());
    var readings =
        parsed.rows().stream()
            .map(row ->
                new MeterReadingPolicy.Reading(
                    row.meterId(), row.observedAt(), row.value(), row.unit()))
            .toList();
    var checked = new MeterReadingPolicy().validate(readings);
    if (!checked.ready()) {
      var problems = new ArrayList<MeterReadingCsvParser.Problem>();
      for (int index : checked.conflictingRows())
        problems.add(new MeterReadingCsvParser.Problem(index, "_row", "READING_CONFLICT"));
      return new Result(false, parsed.rows(), List.of(), problems);
    }
    return new Result(true, parsed.rows(), checked.readings(), List.of());
  }
}
