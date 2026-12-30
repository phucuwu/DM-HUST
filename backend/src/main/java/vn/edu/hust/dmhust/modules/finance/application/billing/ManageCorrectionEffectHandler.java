package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.math.BigInteger;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Consumer;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.*;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.audit.FinanceAudit;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadCorrectionResultScopeHandler.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.MonthResultReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.SourceCorrection;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.MonthResultWriteRepository;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;

/**
 * The financial effect of an accepted source correction, run inside the correction's guarded write
 * transaction after the immutable source revision is written (record 29 R-7: no committed state in
 * which a correction is accepted and its results are not yet resolved).
 *
 * <p>Every generated result of the admitted scope is recalculated through {@link
 * MonthlyChargeAdmission}, generically: whatever the admission reports for rent and utility is
 * used, and any incomplete calculation refuses the whole correction with {@link
 * Refusal#INCOMPLETE_SOURCE} before a write. Then, per current state:
 *
 * <ul>
 *   <li><b>PREVIEW</b> without an invoice: a changed basis is saved as a new preview revision
 *       linked to the origin (the stale preview is invalidated); an unchanged basis is kept.
 *   <li><b>ISSUED</b>, or a reopened PREVIEW that keeps its original invoice: the exact difference
 *       between the recalculated charges and the posted adjusted charges is appended as one
 *       reasoned adjustment per invoice through {@link ManageAdjustmentHandler}; a zero difference
 *       posts nothing. Original lines, total and due date stay unchanged. A reopened preview also
 *       gets the recalculated basis as a new preview revision.
 *   <li><b>NO_CHARGE</b>: a recalculated zero keeps the original no-charge revision. A positive
 *       amount reopens the result as a PREVIEW without invoice, carrying the recalculated basis, so
 *       the only way to bill it is the controlled first issuance of the billing issuer: one
 *       original invoice with its own validated due date, never a second original invoice or an
 *       adjustment of a non-existent one.
 * </ul>
 *
 * <p>Adjustments run first, because they lock invoices before the publication fence; preview saves
 * and reopens then publish their readiness events under the same fence.
 */
public final class ManageCorrectionEffectHandler {
  public enum Refusal {
    INCOMPLETE_SOURCE,
    INCONSISTENT_CALCULATION
  }

  /** Typed refusal before any financial write; the caller rolls the whole correction back. */
  public static final class EffectRefusedException extends IllegalStateException {
    private final Refusal refusal;

    public EffectRefusedException(Refusal refusal) {
      super("Correction effect refused: " + Objects.requireNonNull(refusal));
      this.refusal = refusal;
    }

    public Refusal refusal() {
      return refusal;
    }
  }

  public record Effect(
      List<UUID> invalidatedPreviews,
      List<UUID> reopenedResults,
      List<UUID> unchangedResults,
      ManageAdjustmentHandler.Outcome adjustments) {
    public Effect {
      invalidatedPreviews = List.copyOf(invalidatedPreviews);
      reopenedResults = List.copyOf(reopenedResults);
      unchangedResults = List.copyOf(unchangedResults);
    }

    static Effect none() {
      return new Effect(List.of(), List.of(), List.of(), null);
    }
  }

  private record Recalculated(
      Result result,
      MonthlyChargeAdmission.Calculation calculation,
      MonthlyChargeBasis.Proof proof) {}

  private static final Comparator<Key> ORDER =
      Comparator.comparing(Key::studentAccountId).thenComparing(Key::billingMonth);

  private final TransactionTemplate transaction;
  private final Clock clock;
  private final MonthlyChargeBasis basis;
  private final MonthlyChargeAdmission admission;
  private final MonthResultReadRepository results;
  private final MonthResultWriteRepository writes;
  private final ManageAdjustmentHandler adjustments;
  private final Consumer<AuditEntry> audit;

  public ManageCorrectionEffectHandler(
      PlatformTransactionManager manager,
      Clock clock,
      MonthlyChargeAdmission admission,
      MonthResultReadRepository results,
      MonthResultWriteRepository writes,
      ManageAdjustmentHandler adjustments,
      ObjectMapper json,
      Consumer<AuditEntry> audit) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_MANDATORY);
    this.clock = Objects.requireNonNull(clock);
    basis = new MonthlyChargeBasis(json);
    this.admission = Objects.requireNonNull(admission);
    this.results = Objects.requireNonNull(results);
    this.writes = Objects.requireNonNull(writes);
    this.adjustments = Objects.requireNonNull(adjustments);
    this.audit = Objects.requireNonNull(audit);
  }

  // TRACE: US-S2-F15-002 US-S2-F15-007 US-S2-F15-009 US-S2-F15-010 AC-S2-F15-002-08
  // AC-S2-F15-007-01 AC-S2-F15-007-02 AC-S2-F15-009-02 AC-S2-F15-010-01 BR-RT-03
  public Effect apply(
      UUID actor, UUID requestId, String reason, SourceCorrection origin, Scope scope) {
    Objects.requireNonNull(actor);
    Objects.requireNonNull(requestId);
    Objects.requireNonNull(origin);
    Objects.requireNonNull(scope);
    return transaction.execute(status -> {
      if (!TransactionSynchronizationManager.isActualTransactionActive()
          || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
        throw new IllegalStateException("Correction effect requires the guarded write transaction");
      var generated = scope.generated();
      if (generated.isEmpty()) return Effect.none();

      // Selected: every admitted student of the month (co-residents without a result included);
      // pending: the students whose generated result is recalculated.
      var selected = new TreeMap<LocalDate, Set<UUID>>();
      var pending = new TreeMap<LocalDate, Set<UUID>>();
      for (var r : scope.results())
        selected
            .computeIfAbsent(r.key().billingMonth(), m -> new HashSet<>())
            .add(r.key().studentAccountId());
      for (var r : generated)
        pending
            .computeIfAbsent(r.key().billingMonth(), m -> new HashSet<>())
            .add(r.key().studentAccountId());
      var calculations = new HashMap<LocalDate, List<MonthlyChargeAdmission.Calculation>>();
      var recalculated = new TreeMap<Key, Recalculated>(ORDER);
      var byKey = new HashMap<Key, Result>();
      generated.forEach(r -> byKey.put(r.key(), r));
      for (var month : pending.entrySet()) {
        var calcs =
            List.copyOf(
                admission.admit(
                    month.getKey(),
                    Set.copyOf(selected.get(month.getKey())),
                    Set.copyOf(month.getValue())));
        calculations.put(month.getKey(), calcs);
        for (var c : calcs) {
          var key = new Key(c.studentId(), c.month());
          var result = byKey.get(key);
          if (!month.getKey().equals(c.month()) || result == null || recalculated.containsKey(key))
            throw new EffectRefusedException(Refusal.INCONSISTENT_CALCULATION);
          recalculated.put(key, new Recalculated(result, c, basis.evaluate(c)));
        }
      }
      if (recalculated.size() != generated.size())
        throw new EffectRefusedException(Refusal.INCONSISTENT_CALCULATION);
      // No partial effect: one incomplete source refuses the whole correction.
      if (recalculated.values().stream().anyMatch(r -> !r.proof().complete()))
        throw new EffectRefusedException(Refusal.INCOMPLETE_SOURCE);

      var targets = new ArrayList<ManageAdjustmentHandler.Target>();
      var previews = new TreeMap<LocalDate, List<MonthResultWriteRepository.Preview>>();
      var reopen = new ArrayList<Recalculated>();
      var unchanged = new ArrayList<UUID>();
      for (var r : recalculated.values()) {
        var result = r.result();
        var total = r.proof().total();
        switch (result.state()) {
          case PREVIEW -> {
            if (result.reopened())
              targets.add(new ManageAdjustmentHandler.Target(result.originalInvoiceId(), total));
            var retained =
                results
                    .find(result.resultId())
                    .orElseThrow(() -> new IllegalStateException("Admitted result disappeared"));
            if (retained.currentRevision().revision() != result.revision()
                || !retained.currentRevision().id().equals(result.currentRevisionId())
                || !"PREVIEW".equals(retained.state()))
              throw new IllegalStateException("Admitted preview changed under the guard");
            boolean same =
                basis.matches(retained.currentRevision().basisJson(), r.proof())
                    && basis.sameCoverage(
                        retained.currentRevision().sourceCoverageJson(),
                        r.calculation().coverageJson());
            if (same) unchanged.add(result.resultId());
            else
              previews
                  .computeIfAbsent(result.key().billingMonth(), m -> new ArrayList<>())
                  .add(
                      new MonthResultWriteRepository.Preview(
                          result.key().studentAccountId(),
                          result.key().billingMonth(),
                          r.proof().previewJson(),
                          r.calculation().coverageJson(),
                          origin.id()));
          }
          case ISSUED ->
              targets.add(new ManageAdjustmentHandler.Target(result.originalInvoiceId(), total));
          case NO_CHARGE -> {
            if (total.signum() == 0) unchanged.add(result.resultId());
            else reopen.add(r);
          }
          case ABSENT -> throw new IllegalStateException("Absent result is not generated");
        }
      }
      // G-3 (a): re-read sources the calculations rest on, after the last read, before writing.
      for (var month : calculations.entrySet()) admission.recheck(month.getKey(), month.getValue());

      var at = clock.instant().truncatedTo(ChronoUnit.MICROS);
      ManageAdjustmentHandler.Outcome adjusted = null;
      if (!targets.isEmpty())
        adjusted = adjustments.apply(actor, requestId, origin.id(), targets, reason);
      var invalidated = new ArrayList<UUID>();
      for (var month : previews.values())
        for (var saved : writes.savePreviews(month, actor, at)) {
          if (saved.preservedCompleted() || !"PREVIEW".equals(saved.state()))
            throw new IllegalStateException("Admitted preview was completed under the guard");
          invalidated.add(saved.resultId());
        }
      var reopened = new ArrayList<UUID>();
      for (var r : reopen) {
        var result = r.result();
        var done =
            writes.reopen(
                result.resultId(),
                result.revision(),
                origin.id(),
                r.proof().previewJson(),
                r.calculation().coverageJson(),
                actor,
                at);
        audit.accept(
            FinanceAudit.byFinanceStaff(
                actor,
                FinanceAudit.MONTH_RESULT_REOPENED,
                FinanceAudit.TARGET_MONTH_RESULT,
                result.resultId(),
                FinanceAudit.values(
                    "revision", result.revision(),
                    "state", result.state().name()),
                FinanceAudit.values(
                    "revision", done.revision(),
                    "state", "PREVIEW",
                    "recalculatedTotal", r.proof().total(),
                    "sourceCorrectionId", origin.id(),
                    "ledgerRevision", done.ledgerRevision()),
                reason,
                FinanceAudit.monthStart(result.key().billingMonth())));
        reopened.add(result.resultId());
      }
      return new Effect(invalidated, reopened, unchanged, adjusted);
    });
  }

  /** The recalculated total of one admitted student-month, refusing an incomplete source. */
  // TRACE: US-S2-F15-007 AC-S2-F15-007-01 AC-S2-F15-007-02 BR-RT-03
  public BigInteger recalculatedTotal(UUID student, LocalDate month) {
    Objects.requireNonNull(student);
    Objects.requireNonNull(month);
    return transaction.execute(status -> {
      if (!TransactionSynchronizationManager.isActualTransactionActive()
          || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
        throw new IllegalStateException("Recalculation requires the guarded write transaction");
      var calcs = List.copyOf(admission.admit(month, Set.of(student), Set.of(student)));
      if (calcs.size() != 1
          || !calcs.getFirst().studentId().equals(student)
          || !calcs.getFirst().month().equals(month))
        throw new EffectRefusedException(Refusal.INCONSISTENT_CALCULATION);
      var proof = basis.evaluate(calcs.getFirst());
      if (!proof.complete()) throw new EffectRefusedException(Refusal.INCOMPLETE_SOURCE);
      admission.recheck(month, calcs);
      return proof.total();
    });
  }
}
