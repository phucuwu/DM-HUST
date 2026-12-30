package vn.edu.hust.dmhust.modules.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** S2-F17 T027: the result fingerprint the CSV export compares (research R-06). */
class DebtReportFingerprintTest {

  private static final Instant REFERENCE = Instant.parse("2026-11-01T00:00:00Z");
  private static final String FILTERS = "student=;month=;status=OUTSTANDING";
  private static final UUID INVOICE = UUID.fromString("00000000-0000-0000-0000-00000000000a");
  private static final UUID STUDENT = UUID.fromString("00000000-0000-0000-0000-00000000000b");

  @Test
  @Tag("AC-S2-F17-007-02")
  void theSameInputsGiveTheSameSha256() {
    String first =
        DebtReportFingerprint.of(
            REFERENCE, FILTERS, "v1", List.of(line(650_000)), List.of(), List.of());
    String second =
        DebtReportFingerprint.of(
            REFERENCE, FILTERS, "v1", List.of(line(650_000)), List.of(), List.of());

    assertThat(first).isEqualTo(second).hasSize(64).matches("[0-9a-f]{64}");
  }

  @Test
  @Tag("AC-S2-F17-007-02")
  void aChangeOfReferenceFilterSourceRowOrFlagChangesIt() {
    String base =
        DebtReportFingerprint.of(
            REFERENCE, FILTERS, "v1", List.of(line(650_000)), List.of(), List.of());

    assertThat(
            List.of(
                DebtReportFingerprint.of(
                    REFERENCE.plusSeconds(1),
                    FILTERS,
                    "v1",
                    List.of(line(650_000)),
                    List.of(),
                    List.of()),
                DebtReportFingerprint.of(
                    REFERENCE,
                    FILTERS + ",CREDIT",
                    "v1",
                    List.of(line(650_000)),
                    List.of(),
                    List.of()),
                DebtReportFingerprint.of(
                    REFERENCE, FILTERS, "v2", List.of(line(650_000)), List.of(), List.of()),
                DebtReportFingerprint.of(
                    REFERENCE, FILTERS, "v1", List.of(line(640_000)), List.of(), List.of()),
                DebtReportFingerprint.of(REFERENCE, FILTERS, "v1", List.of(), List.of(), List.of()),
                DebtReportFingerprint.of(
                    REFERENCE,
                    FILTERS,
                    "v1",
                    List.of(line(650_000)),
                    List.of("b|8:20260001|Nguyen An"),
                    List.of()),
                DebtReportFingerprint.of(
                    REFERENCE,
                    FILTERS,
                    "v1",
                    List.of(line(650_000)),
                    List.of("b|8:20260001|Nguyen Anh"),
                    List.of()),
                DebtReportFingerprint.of(
                    REFERENCE,
                    FILTERS,
                    "v1",
                    List.of(line(650_000)),
                    List.of(),
                    List.of("REPORT||INCOMPLETE|[]"))))
        .doesNotContain(base)
        .doesNotHaveDuplicates();
  }

  private static DebtReportLine line(long outstanding) {
    long receipts = 1_050_000 - outstanding;
    return new DebtReportLine(
        INVOICE,
        "INV-1",
        STUDENT,
        YearMonth.of(2026, 10),
        LocalDate.of(2026, 10, 15),
        BigInteger.valueOf(1_000_000),
        BigInteger.valueOf(50_000),
        BigInteger.valueOf(1_050_000),
        BigInteger.valueOf(receipts),
        BigInteger.valueOf(outstanding),
        BigInteger.ZERO);
  }
}
