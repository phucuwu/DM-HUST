package vn.edu.hust.dmhust.modules.finance.application.metering;

import static org.assertj.core.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingImport.Status;

class ReadingImportReportTest {
  private static final String HEADER = "meterId,observedAt,registerValue,unit,evidenceReference\n";
  private static final String ROW =
      "00000000-0000-0000-0000-000000000001,2026-12-01T00:00:00Z,%s,kWh,00000000-0000-0000-0000-000000000002\n";

  @Test
  @Tag("AC-S2-F15-002-02")
  void invalidLastRowRetainsCompleteReportWithoutAcceptedSubset() throws Exception {
    var result =
        new ReadingImportValidation()
            .validate(
                new ByteArrayInputStream(
                    (HEADER + ROW.formatted("1") + ROW.formatted("1.0") + ROW.formatted("1e3"))
                        .getBytes(StandardCharsets.UTF_8)));
    assertThat(result.ready()).isFalse();
    assertThat(result.uniqueReadings()).isEmpty();
    assertThat(result.report())
        .extracting(r -> r.status())
        .containsExactly(Status.VALID, Status.DUPLICATE, Status.EXCEPTION);
    assertThat(result.report()).extracting(r -> r.row()).containsExactly(0, 1, 2);
  }
}
