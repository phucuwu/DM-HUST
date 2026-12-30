package vn.edu.hust.dmhust.modules.finance.application.obligation;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Objects;
import java.util.Optional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.application.port.read.GeneratedObligationReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.GeneratedObligationRow;
import vn.edu.hust.dmhust.modules.finance.contract.ConflictKind;
import vn.edu.hust.dmhust.modules.finance.contract.GeneratedObligationGuard;
import vn.edu.hust.dmhust.modules.finance.contract.ObligationChange;
import vn.edu.hust.dmhust.modules.finance.contract.ObligationCheck;
import vn.edu.hust.dmhust.modules.finance.contract.ObligationConflict;

/**
 * C's implementation of {@link GeneratedObligationGuard} (record 29, not wired into housing). Maps
 * the effective instants to Vietnam business months (G-6) and answers from one lock-free snapshot
 * of Finance's immutable attribution in the caller's transaction. Writes nothing.
 */
public final class ReadGeneratedObligationHandler implements GeneratedObligationGuard {
  /** Record 29 G-6; the calendar of {@code BillingCalendarPolicy} and of the line checks. */
  public static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

  private final GeneratedObligationReadRepository obligations;

  public ReadGeneratedObligationHandler(GeneratedObligationReadRepository obligations) {
    this.obligations = Objects.requireNonNull(obligations);
  }

  // TRACE: US-S2-F15-004 AC-S2-F15-004-05 BR-RT-03 BR-RT-15 BR-RT-16 BR-RT-32 BR-RM-55
  @Override
  public ObligationCheck checkChange(ObligationChange change) {
    Objects.requireNonNull(change);
    if (!TransactionSynchronizationManager.isActualTransactionActive())
      throw new IllegalStateException("The obligation guard joins the caller's transaction");
    var snapshot =
        obligations.read(
            change.roomIds(),
            change.roomTypeIds(),
            change.studentIds(),
            firstTouchedMonth(change.effectiveFrom()),
            change.effectiveToExclusive().map(ReadGeneratedObligationHandler::firstUntouchedMonth));
    var conflicts = snapshot.rows().stream().map(ReadGeneratedObligationHandler::conflict).toList();
    return new ObligationCheck(conflicts.isEmpty(), conflicts, snapshot.committedRevision());
  }

  /** The Vietnam month containing {@code at}: a change effective in its last second touches it. */
  static LocalDate firstTouchedMonth(Instant at) {
    return at.atZone(BUSINESS_ZONE).toLocalDate().withDayOfMonth(1);
  }

  /** The first Vietnam month wholly at or after {@code toExclusive}. */
  static LocalDate firstUntouchedMonth(Instant toExclusive) {
    var local = toExclusive.atZone(BUSINESS_ZONE);
    var month = local.toLocalDate().withDayOfMonth(1);
    boolean monthStart =
        local.getDayOfMonth() == 1 && local.toLocalTime().equals(LocalTime.MIDNIGHT);
    return monthStart ? month : month.plusMonths(1);
  }

  private static ObligationConflict conflict(GeneratedObligationRow row) {
    ConflictKind kind =
        switch (row.source()) {
          case "ISSUED" -> ConflictKind.ISSUED_INVOICE;
          case "NO_CHARGE" -> ConflictKind.NO_CHARGE_RESULT;
          default -> throw new IllegalStateException("Unknown generated-obligation source");
        };
    return new ObligationConflict(
        kind,
        Optional.ofNullable(row.invoiceId()),
        row.monthResultId(),
        row.studentId(),
        row.billingMonth(),
        row.basisRevision().toString(),
        Optional.ofNullable(row.roomId()),
        Optional.ofNullable(row.roomTypeId()));
  }
}
