package vn.edu.hust.dmhust.modules.housing.contract;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Housing's question to Finance before a change that could rewrite generated payment obligations
 * (GeneratedObligationGuard v1, {@code
 * specs/015-s2-metering-billing/contracts/generated-obligation-guard-v1.md}; record 29 G-1, G-3,
 * G-5, G-6, G-7). Housing declares it and Finance implements it over its own {@code
 * GeneratedObligationGuard}, as {@link RoomReservationProbe} is implemented by accommodation:
 * Finance already reads {@code housing.contract}, so a housing dependency on Finance would close a
 * module cycle.
 *
 * <p>MANDATORY caller transaction, after housing has locked its own {@code room_type} and {@code
 * room} rows in constitution §V order. The answer is a snapshot of Finance's immutable attribution:
 * no lock is taken and nothing is written. Housing commits the change only when the answer is
 * {@link ProtectedObligations#allowed()}.
 */
public interface GeneratedObligationProbe {

  /**
   * Whether {@code change} may take effect: refused when an issued invoice, paid or unpaid, or a
   * NO_CHARGE result is attributed to one of its rooms or room types in a Vietnam business month
   * that the change touches, however many unbilled months lie between.
   *
   * @throws IllegalStateException without an active caller transaction
   */
  ProtectedObligations check(HousingChange change);

  /** The housing changes that call the probe (record 29 G-1, confirmed by the housing owner). */
  enum ChangeKind {
    /** A rent rate of a room type, or a scheduled rent change. */
    RENT_RATE,
    /** A room's room type. */
    ROOM_TYPE,
    /** A room type's bed capacity. */
    CAPACITY
  }

  /**
   * A proposed change. The interval is a pair of instants (G-6); every Vietnam business month it
   * touches, even for one second, is protected. An empty {@code effectiveToExclusive} is
   * open-ended.
   */
  record HousingChange(
      Set<UUID> roomIds,
      Set<UUID> roomTypeIds,
      Instant effectiveFrom,
      Optional<Instant> effectiveToExclusive,
      ChangeKind kind) {
    public HousingChange {
      roomIds = Set.copyOf(roomIds);
      roomTypeIds = Set.copyOf(roomTypeIds);
      Objects.requireNonNull(effectiveFrom, "effectiveFrom");
      Objects.requireNonNull(effectiveToExclusive, "effectiveToExclusive");
      Objects.requireNonNull(kind, "kind");
      if (roomIds.isEmpty() && roomTypeIds.isEmpty()) {
        throw new IllegalArgumentException("A housing change needs a room or a room type");
      }
      if (effectiveToExclusive.isPresent() && !effectiveToExclusive.get().isAfter(effectiveFrom)) {
        throw new IllegalArgumentException("Empty housing change interval");
      }
    }
  }

  /**
   * Finance's answer. {@code billingMonths} are the distinct protected months, ascending; the
   * change is allowed exactly when there are none. {@code invoiceIds} are the blocking issued
   * invoices (G-7): a server-side diagnostic for housing, never sent to the Housing Manager. {@code
   * noChargeResults} counts blocking NO_CHARGE results (G-5). {@code financeRevision} is the
   * committed Finance head the snapshot saw.
   */
  record ProtectedObligations(
      List<LocalDate> billingMonths,
      Set<UUID> invoiceIds,
      int noChargeResults,
      long financeRevision) {
    public ProtectedObligations {
      billingMonths = List.copyOf(billingMonths);
      invoiceIds = Set.copyOf(invoiceIds);
      if (noChargeResults < 0 || financeRevision < 0) {
        throw new IllegalArgumentException("Negative count or revision");
      }
      if (billingMonths.isEmpty() != (invoiceIds.isEmpty() && noChargeResults == 0)) {
        throw new IllegalArgumentException("Protected months disagree with the conflicts");
      }
    }

    public boolean allowed() {
      return billingMonths.isEmpty();
    }

    public Optional<LocalDate> latestMonth() {
      return billingMonths.isEmpty() ? Optional.empty() : Optional.of(billingMonths.getLast());
    }
  }
}
