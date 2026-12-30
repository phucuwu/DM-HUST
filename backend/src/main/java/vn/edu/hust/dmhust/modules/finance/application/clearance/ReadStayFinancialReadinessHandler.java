package vn.edu.hust.dmhust.modules.finance.application.clearance;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.finance.application.port.read.FinancialReadinessReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage;
import vn.edu.hust.dmhust.modules.finance.contract.FinancialReadiness;
import vn.edu.hust.dmhust.modules.finance.contract.FinancialReadinessQuery;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.finance.contract.ReadinessBlock;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyFactsBatch;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyFactsPort;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencySegment;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * C-10 {@link FinancialReadinessQuery} for one stay (R-1 option B, C-R1 A): D passes the stay's
 * window, C reads D's residency facts (C-09) with the stay revision D expects, verifies it and
 * derives the months the stay touched, then composes its own readiness over those months with
 * {@link ReadFinancialReadinessHandler}.
 *
 * <p>The stay is verified only when the coverage of the student is complete over the whole window,
 * the stay's revision is the expected one and every segment of the stay is a {@code CheckedIn} or a
 * held {@code Allocated} segment of that revision and student. Otherwise the answer covers no stay
 * revision and blocks with {@code FINANCE_INCOMPLETE} and {@code UNRESOLVED_FINAL_CHARGES}, with
 * unknown debt: C has not read Finance for months it could not establish. A verified stay without
 * any segment is refused (R-2).
 *
 * <p>A month with only a held segment is required too, and {@code NO_CHARGE} resolves it (R-2). A
 * reopened {@code PREVIEW} month is unresolved, which covers an accepted source correction: the
 * correction workflow accepts it and reopens the affected results in one transaction (R-7).
 *
 * <p>No transaction of its own: every statement runs in the caller's transaction, nothing is locked
 * and nothing is written. The answer carries no amount, invoice id or month list (R-6).
 */
@Service
public final class ReadStayFinancialReadinessHandler implements FinancialReadinessQuery {
  /** Billing months are calendar months in Vietnam. */
  static final ZoneId VIETNAM = BusinessCalendar.defaultZone();

  static final String RESIDENT = "CheckedIn";
  static final String HELD = "Allocated";

  private final ResidencyFactsPort residency;
  private final ReadFinancialReadinessHandler finance;

  public ReadStayFinancialReadinessHandler(
      ResidencyFactsPort residency,
      PostedBalanceQuery balances,
      FinancialReadinessReadRepository sources) {
    this.residency = Objects.requireNonNull(residency);
    this.finance = new ReadFinancialReadinessHandler(balances, sources);
  }

  // TRACE: US-S2-F15-001 AC-S2-F15-001-04
  // TRACE: US-S2-F15-009 AC-S2-F15-009-01 AC-S2-F15-009-02 AC-S2-F15-009-03 AC-S2-F15-009-04
  // TRACE: US-S2-F16-006 AC-S2-F16-006-01 BR-S2-PAY-02
  @Override
  public FinancialReadiness evaluate(
      UUID studentId,
      UUID stayId,
      String expectedStayRevision,
      Instant stayFrom,
      Instant stayToExclusive,
      BalanceReference reference) {
    Objects.requireNonNull(studentId);
    Objects.requireNonNull(stayId);
    Objects.requireNonNull(reference);
    if (expectedStayRevision == null || expectedStayRevision.isBlank())
      throw new IllegalArgumentException("Missing expected stay revision");
    if (!Objects.requireNonNull(stayFrom).isBefore(Objects.requireNonNull(stayToExclusive)))
      throw new IllegalArgumentException("The stay window must not be empty");

    ResidencyFactsBatch facts =
        residency.readFacts(
            Set.of(studentId), stayFrom, stayToExclusive, Map.of(stayId, expectedStayRevision));
    Optional<Set<LocalDate>> months =
        stayMonths(facts, studentId, stayId, expectedStayRevision, stayFrom, stayToExclusive);
    if (months.isEmpty()) return unverified(studentId, stayId, reference);

    FinancialReadinessResult result = finance.evaluate(studentId, months.get(), reference);
    return new FinancialReadiness(
        studentId,
        stayId,
        result.hasPositivePostedDebt(),
        result.sourceComplete(),
        result.finalChargesComplete(),
        result.blockingCategories(),
        reference,
        result.financeRevision(),
        Optional.of(expectedStayRevision));
  }

  /**
   * The Vietnam billing months touched by the stay's segments, or empty when the facts do not
   * verify the expected stay over the whole window.
   */
  static Optional<Set<LocalDate>> stayMonths(
      ResidencyFactsBatch facts,
      UUID studentId,
      UUID stayId,
      String expectedRevision,
      Instant from,
      Instant toExclusive) {
    Coverage coverage = facts.coverage().get(studentId);
    if (coverage == null
        || !coverage.complete()
        || !coverage.from().equals(from)
        || !coverage.toExclusive().equals(toExclusive)
        || !expectedRevision.equals(facts.revisions().get(stayId))) return Optional.empty();
    List<ResidencySegment> segments =
        facts.facts().stream().filter(s -> s.stayId().equals(stayId)).toList();
    var months = new HashSet<LocalDate>();
    for (ResidencySegment segment : segments) {
      if (!segment.studentId().equals(studentId)
          || !segment.revision().equals(expectedRevision)
          || !known(segment)) return Optional.empty();
      months.addAll(monthsOf(segment.from(), segment.toExclusive()));
    }
    if (months.isEmpty())
      throw new IllegalArgumentException("The stay has no residency segment in the window");
    return Optional.of(Set.copyOf(months));
  }

  private static boolean known(ResidencySegment segment) {
    return (RESIDENT.equals(segment.status()) && !segment.heldPlace())
        || (HELD.equals(segment.status()) && segment.heldPlace());
  }

  /** Every first-of-month in Vietnam that the half-open interval touches. */
  static Set<LocalDate> monthsOf(Instant from, Instant toExclusive) {
    LocalDate first = from.atZone(VIETNAM).toLocalDate().withDayOfMonth(1);
    LocalDate last = toExclusive.minusNanos(1).atZone(VIETNAM).toLocalDate().withDayOfMonth(1);
    var months = new HashSet<LocalDate>();
    for (LocalDate m = first; !m.isAfter(last); m = m.plusMonths(1)) months.add(m);
    return months;
  }

  /** C could not establish the stay's months: nothing is known, nothing is ready. */
  private static FinancialReadiness unverified(
      UUID studentId, UUID stayId, BalanceReference reference) {
    return new FinancialReadiness(
        studentId,
        stayId,
        Optional.empty(),
        false,
        false,
        EnumSet.of(ReadinessBlock.FINANCE_INCOMPLETE, ReadinessBlock.UNRESOLVED_FINAL_CHARGES),
        reference,
        0,
        Optional.empty());
  }
}
