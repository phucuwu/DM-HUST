package vn.edu.hust.dmhust.modules.notification.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;

/**
 * The {@code resultFingerprint} of a debt report (research R-06): a SHA-256 over the reference, the
 * applied filters, the source contract revision, the ordered rows, their students' labels and the
 * flags. The CSV request repeats it; a recomputed report with another fingerprint is a changed
 * result (AC-S2-F17-007-02). Pure Java.
 */
public final class DebtReportFingerprint {

  private DebtReportFingerprint() {}

  /**
   * @param filters the canonical text of the applied filters
   * @param sourceRevision the revision of the balance source the rows were read from
   * @param students the canonical text of each shown student label, in row order
   * @param flags the canonical text of each flag, in report order
   * @return 64 lower-case hexadecimal characters
   */
  // TRACE: US-S2-F17-007 AC-S2-F17-007-02
  public static String of(
      Instant reference,
      String filters,
      String sourceRevision,
      List<DebtReportLine> lines,
      List<String> students,
      List<String> flags) {
    // Hashed field by field: the whole text of a long report would exist three times in memory.
    MessageDigest text = sha256();
    field(text, "reference", Objects.requireNonNull(reference).toString());
    field(text, "filters", Objects.requireNonNull(filters));
    field(text, "source", Objects.requireNonNull(sourceRevision));
    for (DebtReportLine line : lines) {
      field(
          text,
          "row",
          String.join(
              "|",
              line.invoiceId().toString(),
              line.invoiceRef(),
              line.studentAccountId().toString(),
              line.billingMonth().toString(),
              line.dueDate().toString(),
              line.originalCharges().toString(),
              String.valueOf(line.netAdjustments()),
              String.valueOf(line.adjustedCharges()),
              String.valueOf(line.netConfirmedReceipts()),
              String.valueOf(line.outstanding()),
              String.valueOf(line.credit())));
    }
    for (String student : students) {
      field(text, "student", student);
    }
    for (String flag : flags) {
      field(text, "flag", flag);
    }
    return HexFormat.of().formatHex(text.digest());
  }

  private static MessageDigest sha256() {
    try {
      return MessageDigest.getInstance("SHA-256");
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is required by every Java platform", e);
    }
  }

  // Length-prefixed, so no value can imitate a field boundary.
  private static void field(MessageDigest text, String name, String value) {
    text.update(
        (name + ':' + value.length() + ':' + value + '\n').getBytes(StandardCharsets.UTF_8));
  }
}
