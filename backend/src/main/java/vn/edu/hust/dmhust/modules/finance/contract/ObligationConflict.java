package vn.edu.hust.dmhust.modules.finance.contract;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * One generated attribution that blocks a housing change. Housing needs the invoice list (record 29
 * G-7), so an issued invoice carries its id; it is a housing diagnostic, never clearance data and
 * never an amount. {@code basisRevision} is the month-result revision the invoice was issued from,
 * or the current revision of a NO_CHARGE result. Room and room type are empty only for a NO_CHARGE
 * result whose retained basis cannot show which rooms it covered, which blocks fail-closed, or one
 * found through {@code studentIds} that covered no room.
 */
public record ObligationConflict(
    ConflictKind kind,
    Optional<UUID> invoiceId,
    UUID monthResultId,
    UUID studentId,
    LocalDate billingMonth,
    String basisRevision,
    Optional<UUID> roomId,
    Optional<UUID> roomTypeId) {

  public ObligationConflict {
    Objects.requireNonNull(kind);
    Objects.requireNonNull(invoiceId);
    Objects.requireNonNull(monthResultId);
    Objects.requireNonNull(studentId);
    Objects.requireNonNull(billingMonth);
    Objects.requireNonNull(basisRevision);
    Objects.requireNonNull(roomId);
    Objects.requireNonNull(roomTypeId);
    if (billingMonth.getDayOfMonth() != 1)
      throw new IllegalArgumentException("Billing month must start on day 1");
    if (basisRevision.isBlank()) throw new IllegalArgumentException("Blank basis revision");
    if (invoiceId.isPresent() != (kind == ConflictKind.ISSUED_INVOICE))
      throw new IllegalArgumentException("Only an issued conflict has an invoice");
    if (kind == ConflictKind.ISSUED_INVOICE && (roomId.isEmpty() || roomTypeId.isEmpty()))
      throw new IllegalArgumentException("An issued line is always attributed");
  }
}
