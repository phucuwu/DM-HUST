package vn.edu.hust.dmhust.modules.notification.domain;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** S2-F17 T030: the CSV format of the debt-report export (research R-06). */
class CsvWriterTest {

  @Test
  @Tag("AC-S2-F17-007-01")
  void theCsvStartsWithTheBomAndAHeaderAndKeepsVietnameseNames() {
    String csv =
        write(
            List.of("reference", "studentName", "outstanding"),
            List.of("Trần Thị Bình"),
            name -> List.of("2026-12-07T00:00:00Z", name, "650000"));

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
        write(
            List.of("reference", "invoiceRef"),
            List.of("INV-1", "INV-2"),
            invoice -> List.of(reference, invoice));

    List<String> lines = List.of(csv.substring(CsvWriter.BOM.length()).split("\r\n"));
    assertThat(lines)
        .containsExactly("reference,invoiceRef", reference + ",INV-1", reference + ",INV-2");
  }

  @Test
  @Tag("AC-S2-F17-007-01")
  void writesExactUtf8BytesForQuotedFormulasAndMultilineText() {
    String csv =
        write(
            List.of("ref", "amount"),
            List.of("=1,2", "Trần \"A\"\r\nB"),
            ref -> List.of(ref, "-5"));
    String expected = "\uFEFFref,amount\r\n\"'=1,2\",'-5\r\n\"Trần \"\"A\"\"\r\nB\",'-5\r\n";
    assertThat(csv.getBytes(UTF_8)).isEqualTo(expected.getBytes(UTF_8));
  }

  private static String write(
      List<String> header, List<String> rows, Function<String, List<String>> cells) {
    return new String(CsvWriter.write(header, rows, cells), UTF_8);
  }
}
