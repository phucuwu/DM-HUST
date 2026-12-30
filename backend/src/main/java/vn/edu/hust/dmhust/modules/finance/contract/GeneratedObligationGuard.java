package vn.edu.hust.dmhust.modules.finance.contract;

/**
 * GeneratedObligationGuard v1, AGREED in record 29, implemented but not wired
 * (specs/015-s2-metering-billing/contracts/generated-obligation-guard-v1.md). Housing calls it
 * (G-1) before committing a rent-rate, room-type or capacity change; that list is the proposal's
 * working assumption until housing confirms it. Room transfers and allocation corrections are not
 * callers: D uses {@link FinanceBillingGuard} and the correction workflow (G-4).
 *
 * <p>MANDATORY caller transaction, after the caller's own housing locks (constitution §V order).
 * The check is a pure snapshot read of Finance's immutable attribution: it joins the caller's
 * transaction, takes no row or advisory lock, writes nothing and never reads or locks a housing
 * table. Race protocol (G-3) is (a)+(c): housing schedules a change only after the latest month
 * with a result for its scope (c), and issuance re-checks the effective housing revision after
 * reading {@link EffectiveHousingFactsPort} (a); (a) is issuance-side work outside this port.
 */
public interface GeneratedObligationGuard {
  /**
   * Answers whether {@code change} may take effect. A change is refused when an issued invoice,
   * paid or unpaid, or a NO_CHARGE result is attributed to one of its rooms, room types or students
   * in a Vietnam business month the change touches, however many unbilled months lie between. A
   * PREVIEW result is not an obligation and does not block.
   *
   * @throws IllegalStateException without an active caller transaction or when Finance's
   *     publication fence is missing
   */
  ObligationCheck checkChange(ObligationChange change);
}
