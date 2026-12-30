package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.math.BigInteger;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.*;
import org.springframework.transaction.*;
import org.springframework.transaction.support.*;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.audit.FinanceAudit;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.BillingIssueSelectionReadRepository.*;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;

/**
 * Internal issuer: request identities only, mandatory fresh server calculation, caller transaction.
 */
public final class ManageBillingIssueHandler {
  private static final Comparator<UUID> KEY_ORDER = Comparator.comparing(UUID::toString);

  private interface Admit {
    List<MonthlyChargeAdmission.Calculation> apply(
        LocalDate month, Set<UUID> selected, Set<UUID> pending);
  }

  private interface Issue {
    PublicationWriteRepository.Published apply(
        List<BillingIssueRecord> positive,
        List<BillingIssueWriteRepository.ZeroResult> zero,
        UUID actor,
        Instant at);
  }

  public record Item(
      UUID studentId,
      UUID resultId,
      BillingIssuePolicy.Action action,
      UUID invoiceId,
      BigInteger amount,
      LocalDate dueDate) {
    public Item {
      Objects.requireNonNull(studentId);
      Objects.requireNonNull(resultId);
      Objects.requireNonNull(action);
      if (Objects.requireNonNull(amount).signum() < 0
          || amount.compareTo(BigInteger.TEN.pow(28)) >= 0
          || (invoiceId != null) != (amount.signum() > 0)
          || (dueDate != null) != (invoiceId != null)
          || (action == BillingIssuePolicy.Action.ISSUE && invoiceId == null)
          || (action == BillingIssuePolicy.Action.NO_CHARGE && invoiceId != null))
        throw new IllegalArgumentException("Invalid issued item identity, amount or due date");
    }
  }

  public record Outcome(
      LocalDate month,
      LocalDate requestedDueDate,
      List<Item> items,
      Long ledgerRevision,
      Instant postedAt) {
    public Outcome {
      Objects.requireNonNull(month);
      Objects.requireNonNull(requestedDueDate);
      items = List.copyOf(items);
      boolean posted =
          items.stream().anyMatch(i -> i.action() != BillingIssuePolicy.Action.PRESERVE);
      if (month.getDayOfMonth() != 1
          || items.isEmpty()
          || items.size() > 250
          || items.stream().map(Item::studentId).distinct().count() != items.size()
          || items.stream().map(Item::resultId).distinct().count() != items.size()
          || (posted
              ? ledgerRevision == null || ledgerRevision < 1 || postedAt == null
              : ledgerRevision != null || postedAt != null))
        throw new IllegalArgumentException("Invalid issue outcome publication or scope");
    }
  }

  private final TransactionTemplate transaction;
  private final Clock clock;
  private final ZoneId businessZone;
  private final MonthlyChargeBasis basis;
  private final Function<FinanceRequest, Optional<String>> claim;
  private final BiConsumer<FinanceRequest, String> complete;
  private final Consumer<Set<UUID>> lockStudents;
  private final BiFunction<LocalDate, Set<UUID>, List<Selection>> selections;
  private final Function<UUID, Optional<MonthResultReadRepository.Current>> results;
  private final Admit calculate;
  private final BiConsumer<LocalDate, List<MonthlyChargeAdmission.Calculation>> recheck;
  private final Issue issue;
  private final Consumer<AuditEntry> audit;
  private final ObjectReader reader;
  private final ObjectWriter writer;

  public ManageBillingIssueHandler(
      PlatformTransactionManager manager,
      Clock clock,
      ZoneId zone,
      RequestWriteRepository requests,
      FinanceBillingGuard guards,
      BillingIssueSelectionReadRepository selections,
      MonthResultReadRepository results,
      MonthlyChargeAdmission calculation,
      BillingIssueWriteRepository issues,
      ObjectMapper json,
      Consumer<AuditEntry> audit) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_MANDATORY);
    this.clock = Objects.requireNonNull(clock);
    businessZone = Objects.requireNonNull(zone);
    basis = new MonthlyChargeBasis(json);
    claim = Objects.requireNonNull(requests)::claim;
    complete = requests::complete;
    lockStudents = Objects.requireNonNull(guards)::lock;
    this.selections = Objects.requireNonNull(selections)::read;
    this.results = Objects.requireNonNull(results)::find;
    calculate = Objects.requireNonNull(calculation)::admit;
    recheck = calculation::recheck;
    issue = Objects.requireNonNull(issues)::issue;
    this.audit = Objects.requireNonNull(audit);
    reader =
        json.readerFor(Outcome.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    writer = json.writer();
  }

  // TRACE: US-S2-F15-006 AC-S2-F15-006-01 AC-S2-F15-006-02 AC-S2-F15-006-04
  // TRACE: US-S2-F15-006 AC-S2-F15-006-03 BR-RT-03 BR-RM-55
  // TRACE: US-S2-F15-006 AC-S2-F15-006-05 AC-S2-F15-006-06
  // TRACE: US-S2-F15-010 AC-S2-F15-010-01
  public Outcome issue(
      UUID actor,
      UUID requestId,
      LocalDate month,
      LocalDate due,
      String expectedBatchRevision,
      Map<UUID, UUID> selectedBasisRevisions) {
    Objects.requireNonNull(actor);
    Objects.requireNonNull(month);
    Objects.requireNonNull(due);
    var selected = Map.copyOf(selectedBasisRevisions);
    if (month.getDayOfMonth() != 1
        || selected.isEmpty()
        || selected.size() > 250
        || Objects.requireNonNull(expectedBatchRevision).isBlank()
        || expectedBatchRevision.codePointCount(0, expectedBatchRevision.length()) > 128)
      throw new IllegalArgumentException("Invalid issue selection or revision");
    var keys = selected.keySet().stream().sorted(KEY_ORDER).toList();
    var values = new ArrayList<>(List.of(month.toString(), due.toString(), expectedBatchRevision));
    for (var id : keys) values.add(id + ":" + selected.get(id));
    var at = clock.instant().truncatedTo(ChronoUnit.MICROS);
    var key =
        new FinanceRequest(
            actor,
            "BILLING_ISSUE_ADMITTED_V1",
            month.toString(),
            requestId,
            MonthlyChargeBasis.digest("F15-ADMITTED-ISSUE:v1", values),
            at);
    return transaction.execute(s -> {
      if (!TransactionSynchronizationManager.isActualTransactionActive()
          || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
        throw new IllegalStateException("Issuer requires an authorized caller write transaction");
      var cached = claim.apply(key);
      if (cached.isPresent()) {
        Outcome original = Objects.requireNonNull(reader.readValue(cached.get()));
        var originalIds = original.items().stream().map(Item::studentId).toList();
        if (!month.equals(original.month())
            || !due.equals(original.requestedDueDate())
            || originalIds.size() != keys.size()
            || !new HashSet<>(originalIds).equals(selected.keySet()))
          throw new IllegalStateException("Invalid original admitted issue response");
        return original;
      }
      var current = readSelection(month, selected.keySet());
      var actualRevision = batchRevision(current);
      if (!actualRevision.equals(expectedBatchRevision))
        throw new IllegalStateException("Stale billing batch");
      var pending = new LinkedHashSet<UUID>();
      for (var row : current) {
        if (row.state() == State.MISSING)
          throw new IllegalStateException("Missing prepared month result");
        if (row.state() == State.PREVIEW) {
          if (row.invoiceId() != null)
            throw new IllegalStateException("Original invoice requires linked adjustments");
          if (!row.basisRevisionId().equals(selected.get(row.studentAccountId())))
            throw new IllegalStateException("Stale selected preview revision");
          pending.add(row.studentAccountId());
        }
      }
      var calculations = new HashMap<UUID, MonthlyChargeAdmission.Calculation>();
      if (!pending.isEmpty())
        for (var c : List.copyOf(calculate.apply(month, selected.keySet(), Set.copyOf(pending)))) {
          if (!month.equals(c.month())
              || !pending.contains(c.studentId())
              || calculations.putIfAbsent(c.studentId(), c) != null)
            throw new IllegalStateException("Foreign or duplicate server charge calculation");
        }
      if (!calculations.keySet().equals(pending))
        throw new IllegalStateException("Missing server charge calculation");
      // Admission owns earlier source tiers and the complete contributor billing-guard set.
      // Selected keys are already held; re-acquisition introduces no earlier lock after sources.
      lockStudents.accept(selected.keySet());
      var guarded = readSelection(month, selected.keySet());
      if (!batchRevision(guarded).equals(actualRevision))
        throw new IllegalStateException("Billing selection changed during source admission");
      var facts = new ArrayList<BillingIssuePolicy.Selected>();
      var proofs = new HashMap<UUID, MonthlyChargeBasis.Proof>();
      for (var row : guarded) {
        var id = row.studentAccountId();
        if (row.state() != State.PREVIEW) {
          facts.add(
              new BillingIssuePolicy.Completed(
                  YearMonth.from(month),
                  id,
                  row.resultId(),
                  Optional.ofNullable(row.invoiceId()),
                  row.invoiceId() == null ? BigInteger.ZERO : row.originalTotal()));
          continue;
        }
        var calculation = calculations.get(id);
        var proof = basis.evaluate(calculation);
        proofs.put(id, proof);
        var retained =
            results
                .apply(row.resultId())
                .orElseThrow(() -> new IllegalStateException("Prepared result disappeared"));
        if (!retained.id().equals(row.resultId())
            || !retained.studentAccountId().equals(id)
            || !retained.billingMonth().equals(month)
            || !retained.currentRevision().id().equals(row.basisRevisionId())
            || retained.currentRevision().revision() != row.revision()
            || !"PREVIEW".equals(retained.state())
            || !"PREVIEW".equals(retained.currentRevision().state())
            || retained.originalInvoiceId().isPresent())
          throw new IllegalStateException("Changed prepared result identity or state");
        facts.add(
            new BillingIssuePolicy.Pending(
                YearMonth.from(month),
                id,
                row.resultId(),
                proof.total(),
                calculation.lines().stream().map(BillingIssueRecord.Line::roundedAmount).toList(),
                proof.complete(),
                basis.matches(retained.currentRevision().basisJson(), proof)
                    && basis.sameCoverage(
                        retained.currentRevision().sourceCoverageJson(),
                        calculation.coverageJson())));
      }
      var issuanceAt = clock.instant().truncatedTo(ChronoUnit.MICROS);
      var monthEnd = month.plusMonths(1).atStartOfDay(businessZone).toInstant();
      if (issuanceAt.isBefore(at)
          || calculations.values().stream()
              .anyMatch(
                  c -> c.calculatedAt().isAfter(issuanceAt) || c.calculatedAt().isBefore(monthEnd)))
        throw new IllegalStateException("Regressed issue clock or invalid server calculation time");
      var plan =
          new BillingIssuePolicy(Clock.fixed(issuanceAt, ZoneOffset.UTC), businessZone)
              .prepare(YearMonth.from(month), due, expectedBatchRevision, actualRevision, facts);
      if (!plan.ready())
        throw new IllegalStateException("Billing batch not ready: " + plan.reason());
      var rowsByStudent = new HashMap<UUID, Selection>();
      for (var row : guarded) rowsByStudent.put(row.studentAccountId(), row);
      var positive = new ArrayList<BillingIssueRecord>();
      var zero = new ArrayList<BillingIssueWriteRepository.ZeroResult>();
      var items = new ArrayList<Item>();
      for (var decision : plan.decisions()) {
        var id = decision.selected().studentId();
        var row = rowsByStudent.get(id);
        switch (decision.action()) {
          case PRESERVE ->
              items.add(
                  new Item(
                      id,
                      row.resultId(),
                      decision.action(),
                      row.invoiceId(),
                      row.invoiceId() == null ? BigInteger.ZERO : row.originalTotal(),
                      row.originalDueDate()));
          case ISSUE -> {
            var invoice = UUID.randomUUID();
            positive.add(
                new BillingIssueRecord(
                    invoice,
                    row.resultId(),
                    row.basisRevisionId(),
                    id,
                    month,
                    due,
                    proofs.get(id).total(),
                    calculations.get(id).lines()));
            items.add(
                new Item(
                    id, row.resultId(), decision.action(), invoice, proofs.get(id).total(), due));
          }
          case NO_CHARGE -> {
            zero.add(
                new BillingIssueWriteRepository.ZeroResult(
                    row.resultId(), row.basisRevisionId(), id, month));
            items.add(new Item(id, row.resultId(), decision.action(), null, BigInteger.ZERO, null));
          }
        }
      }
      // G-3 (a): housing changes take no Finance guard; re-read its revisions just before writing.
      if (!calculations.isEmpty()) recheck.accept(month, List.copyOf(calculations.values()));
      var posted =
          positive.isEmpty() && zero.isEmpty()
              ? null
              : issue.apply(positive, zero, actor, issuanceAt);
      if (posted != null) record(actor, positive, zero, posted.revision());
      var outcome =
          new Outcome(
              month,
              due,
              items,
              posted == null ? null : posted.revision(),
              posted == null ? null : posted.postedAt());
      complete.accept(key, writer.writeValueAsString(outcome));
      return outcome;
    });
  }

  /** One entry per issued invoice and per no-charge result, in the issuing transaction. */
  // TRACE: US-S2-F15-010 AC-S2-F15-010-01
  private void record(
      UUID actor,
      List<BillingIssueRecord> positive,
      List<BillingIssueWriteRepository.ZeroResult> zero,
      long ledgerRevision) {
    for (var invoice : positive)
      audit.accept(
          FinanceAudit.byFinanceStaff(
              actor,
              FinanceAudit.INVOICE_ISSUED,
              FinanceAudit.TARGET_INVOICE,
              invoice.invoiceId(),
              Map.of(),
              FinanceAudit.values(
                  "resultId", invoice.resultId(),
                  "studentAccountId", invoice.studentAccountId(),
                  "billingMonth", invoice.billingMonth(),
                  "originalTotal", invoice.originalTotal(),
                  "dueDate", invoice.dueDate(),
                  "basisRevision", invoice.basisRevisionId(),
                  "ledgerRevision", ledgerRevision),
              null,
              FinanceAudit.monthStart(invoice.billingMonth())));
    for (var result : zero)
      audit.accept(
          FinanceAudit.byFinanceStaff(
              actor,
              FinanceAudit.MONTH_RESULT_NO_CHARGE,
              FinanceAudit.TARGET_MONTH_RESULT,
              result.resultId(),
              Map.of(),
              FinanceAudit.values(
                  "studentAccountId", result.studentAccountId(),
                  "billingMonth", result.billingMonth(),
                  "basisRevision", result.basisRevisionId(),
                  "ledgerRevision", ledgerRevision),
              null,
              FinanceAudit.monthStart(result.billingMonth())));
  }

  // TRACE: US-S2-F15-006 AC-S2-F15-006-02 AC-S2-F15-006-04
  public static String batchRevision(List<Selection> selections) {
    var values = new ArrayList<String>();
    for (var row :
        selections.stream()
            .sorted(Comparator.comparing(Selection::studentAccountId, KEY_ORDER))
            .toList())
      values.add(
          row.studentAccountId()
              + ":"
              + row.billingMonth()
              + ":"
              + row.state()
              + ":"
              + row.resultId()
              + ":"
              + row.revision()
              + ":"
              + row.basisRevisionId());
    return MonthlyChargeBasis.digest("F15-ADMITTED-BATCH:v1", values);
  }

  private List<Selection> readSelection(LocalDate month, Set<UUID> selected) {
    var current = List.copyOf(selections.apply(month, selected));
    if (current.size() != selected.size()
        || current.stream()
            .anyMatch(
                c -> !month.equals(c.billingMonth()) || !selected.contains(c.studentAccountId()))
        || current.stream().map(Selection::studentAccountId).distinct().count() != current.size())
      throw new IllegalStateException("Incomplete or foreign Finance issue selection");
    return current;
  }
}
