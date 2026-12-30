package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * One generated attribution. {@code source} is {@code ISSUED} for an invoice line or {@code
 * NO_CHARGE} for a NO_CHARGE result. {@code invoiceId} is null for a NO_CHARGE result; room and
 * room type are null when its retained basis cannot show them.
 */
public record GeneratedObligationRow(
    String source,
    UUID invoiceId,
    UUID monthResultId,
    UUID studentId,
    LocalDate billingMonth,
    UUID basisRevision,
    UUID roomId,
    UUID roomTypeId) {
  public GeneratedObligationRow {
    Objects.requireNonNull(source);
    Objects.requireNonNull(monthResultId);
    Objects.requireNonNull(studentId);
    Objects.requireNonNull(billingMonth);
    Objects.requireNonNull(basisRevision);
  }
}
