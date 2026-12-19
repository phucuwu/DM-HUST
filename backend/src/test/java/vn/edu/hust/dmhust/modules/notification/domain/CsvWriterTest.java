package vn.edu.hust.dmhust.modules.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** S2-F17 T030: the CSV format of the debt-report export (research R-06). */
class CsvWriterTest {

  @Test
  @Tag("AC-S2-F17-007-01")
  void theCsvStartsWithTheBomAndAHeaderAndKeepsVietnameseNames() {
    String csv =
        CsvWriter.write(
            List.of("reference", "studentName", "outstanding"),
            List.of(List.of("2026-12-07T00:00:00Z", "Trần Thị Bình", "650000")));

    assertThat(csv).startsWith(CsvWriter.BOM + "reference,studentName,outstanding\r\n");
    assertThat(csv).endsWith("2026-12-07T00:00:00Z,Trần Thị Bình,650000\r\n");
  }

  @Test
  @Tag("AC-S2-F17-007-01")
  void formulaCellsAreNeutralizedAndSpecialCharactersQuoted() {
    assertThat(CsvWriter.cell("=SUM(A1:A9)")).isEqualTo("'=SUM(A1:A9)");
    assertThat(CsvWriter.cell("+1")).isEqualTo("'+1");
    assertThat(CsvWriter.cell("-20000")).isEqualTo("'-20000");
    assertThat(CsvWriter.cell("@cmd")).isEqualTo("'@cmd");
    assertThat(CsvWriter.cell("Nguyễn, Văn \"A\"")).isEqualTo("\"Nguyễn, Văn \"\"A\"\"\"");
    assertThat(CsvWriter.cell(null)).isEmpty();
  }

  @Test
  @Tag("AC-S2-F17-007-01")
  void everyRowCarriesTheReferenceItWasGivenAndRowsEndWithCrLf() {
    String reference = "2026-11-01T00:00:00Z";
    String csv =
        CsvWriter.write(
            List.of("reference", "invoiceRef"),
            List.of(List.of(reference, "INV-1"), List.of(reference, "INV-2")));

    List<String> lines = List.of(csv.substring(CsvWriter.BOM.length()).split("\r\n"));
    assertThat(lines)
        .containsExactly("reference,invoiceRef", reference + ",INV-1", reference + ",INV-2");
  }
}
