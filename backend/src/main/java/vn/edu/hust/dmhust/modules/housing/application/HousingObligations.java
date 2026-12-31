package vn.edu.hust.dmhust.modules.housing.application;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.housing.contract.GeneratedObligationProbe;
import vn.edu.hust.dmhust.modules.housing.contract.GeneratedObligationProbe.HousingChange;
import vn.edu.hust.dmhust.modules.housing.contract.GeneratedObligationProbe.ProtectedObligations;
import vn.edu.hust.dmhust.modules.housing.domain.HousingError;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ErrorKind;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * Housing's call of Finance's generated-obligation guard (record 29 G-1, G-3, G-5, G-7). Every
 * rent-rate, room-type or capacity change calls {@link #requireNoneGenerated} inside its
 * transaction, after its own {@code room_type} and {@code room} locks and before it writes.
 *
 * <p>Data minimisation: the Housing Manager gets the protected months only (409 {@code
 * GENERATED_OBLIGATIONS_EXIST}, one {@code BILLED_MONTH} detail per month). Invoice ids, which
 * housing receives under G-7, stay in the server log.
 */
@Component
public class HousingObligations {

  private static final Logger LOG = LoggerFactory.getLogger(HousingObligations.class);

  private final GeneratedObligationProbe probe;

  public HousingObligations(GeneratedObligationProbe probe) {
    this.probe = probe;
  }

  /** The latest month already billed for the change's scope that the change would touch. */
  // TRACE: US-S1-F04-009 AC-S1-F04-009-04 BR-RT-15 BR-RT-16 BR-RT-32
  // TRACE: US-S1-F04-009 AC-S1-F04-009-05 BR-RM-44 BR-RM-55
  public Optional<YearMonth> latestBilledMonth(HousingChange change) {
    return probe.check(change).latestMonth().map(YearMonth::from);
  }

  /**
   * @throws DomainException 409 {@code GENERATED_OBLIGATIONS_EXIST} when an issued invoice, paid or
   *     unpaid, or a NO_CHARGE result is attributed to the change's scope in a month it touches
   */
  // TRACE: US-S2-F15-004 AC-S2-F15-004-05 BR-RT-15 BR-RT-16 BR-RT-32 BR-RM-55
  public void requireNoneGenerated(HousingChange change) {
    ProtectedObligations answer = probe.check(change);
    if (answer.allowed()) {
      return;
    }
    LocalDate latest = answer.latestMonth().orElseThrow();
    LOG.info(
        "Housing change {} refused for rooms {} and room types {}: generated obligations in {};"
            + " invoices {}, NO_CHARGE results {}, finance revision {}",
        change.kind(),
        change.roomIds(),
        change.roomTypeIds(),
        answer.billingMonths(),
        answer.invoiceIds(),
        answer.noChargeResults(),
        answer.financeRevision());
    List<ValidationError> months =
        answer.billingMonths().stream()
            .map(m ->
                new ValidationError(
                    "billingMonth", HousingError.BILLED_MONTH.name(), YearMonth.from(m).toString()))
            .toList();
    throw new DomainException(
        ErrorKind.CONFLICT,
        HousingError.GENERATED_OBLIGATIONS_EXIST.name(),
        HousingError.GENERATED_OBLIGATIONS_EXIST.message()
            + " The change can take effect only after "
            + YearMonth.from(latest)
            + ".",
        months,
        null);
  }
}
