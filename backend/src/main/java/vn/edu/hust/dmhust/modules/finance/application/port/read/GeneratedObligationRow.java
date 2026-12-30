package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * One generated attribution. {@code source} is {@code ISSUED} for an invoice line or {@code
 * NO_CHARGE} for a NO_CHARGE result. {@code invoiceId} is null for a NO_CHARGE result; room and
 * room type are null when its retained basis cannot show them. {@code gap} says why a NO_CHARGE
 * result has no readable room: {@link #NO_ROOMS} when its basis names no line at all, {@link
 * #UNREADABLE} when a line or the basis cannot be read; null otherwise.
 */
public record GeneratedObligationRow(
    String source,
    UUID invoiceId,
    UUID monthResultId,
    UUID studentId,
    LocalDate billingMonth,
    UUID basisRevision,
    UUID roomId,
    UUID roomTypeId,
    String gap) {
  /** The basis names no line: the result may be attributed through residency. */
  public static final String NO_ROOMS = "NO_ROOMS";

  /** A line or the basis cannot be read: fail-closed. */
  public static final String UNREADABLE = "UNREADABLE";

  public GeneratedObligationRow {
    Objects.requireNonNull(source);
    Objects.requireNonNull(monthResultId);
    Objects.requireNonNull(studentId);
    Objects.requireNonNull(billingMonth);
    Objects.requireNonNull(basisRevision);
  }
}
