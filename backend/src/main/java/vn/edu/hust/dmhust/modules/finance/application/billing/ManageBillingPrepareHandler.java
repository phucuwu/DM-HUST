package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.*;
import org.springframework.transaction.*;
import org.springframework.transaction.support.*;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.BillingIssueSelectionReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.BillingIssueSelectionReadRepository.*;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceRequest;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.MonthResultWriteRepository.*;

/**
 * Internal month-end preparation from required guarded server facts; accepts no request charges.
 */
public final class ManageBillingPrepareHandler {
  private interface Admit {
    List<MonthlyChargeAdmission.Calculation> apply(
        LocalDate month, Set<UUID> selected, Set<UUID> pending);
  }

  private interface Save {
    List<SavedPreview> apply(List<Preview> previews, UUID actor, Instant at);
  }

  /**
   * {@code batchId} is the B-1 prepared batch the preparation retained; a replay of the same
   * request returns the same id (B-2), a new preparation a new one.
   */
  public record Outcome(
      UUID batchId, LocalDate month, String batchRevision, List<SavedPreview> results) {
    public Outcome {
      Objects.requireNonNull(batchId);
      Objects.requireNonNull(month);
      Objects.requireNonNull(batchRevision);
      results = List.copyOf(results);
      if (month.getDayOfMonth() != 1
          || batchRevision.isBlank()
          || results.isEmpty()
          || results.size() > 250
          || results.stream().anyMatch(r -> !r.billingMonth().equals(month))
          || results.stream().map(SavedPreview::studentAccountId).distinct().count()
              != results.size())
        throw new IllegalArgumentException("Invalid original preparation outcome");
    }
  }

  private final TransactionTemplate transaction;
  private final Clock clock;
  private final ZoneId zone;
  private final MonthlyChargeBasis basis;
  private final Function<FinanceRequest, Optional<String>> claim;
  private final BiConsumer<FinanceRequest, String> complete;
  private final BiFunction<LocalDate, Set<UUID>, List<Selection>> selections;
  private final Admit admit;
  private final Consumer<Set<UUID>> lockStudents;
  private final Save save;
  private final Consumer<BillingBatchWriteRepository.Batch> retain;
  private final ObjectReader reader;
  private final ObjectWriter writer;

  public ManageBillingPrepareHandler(
      PlatformTransactionManager manager,
      Clock clock,
      ZoneId zone,
      RequestWriteRepository requests,
      BillingIssueSelectionReadRepository selections,
      MonthlyChargeAdmission admission,
      FinanceBillingGuard guards,
      MonthResultWriteRepository writes,
      BillingBatchWriteRepository batches,
      ObjectMapper json) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_MANDATORY);
    this.clock = Objects.requireNonNull(clock);
    this.zone = Objects.requireNonNull(zone);
    basis = new MonthlyChargeBasis(json);
    claim = Objects.requireNonNull(requests)::claim;
    complete = requests::complete;
    this.selections = Objects.requireNonNull(selections)::read;
    admit = Objects.requireNonNull(admission)::admit;
    lockStudents = Objects.requireNonNull(guards)::lock;
    save = Objects.requireNonNull(writes)::savePreviews;
    retain = Objects.requireNonNull(batches)::save;
    reader =
        json.readerFor(Outcome.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    writer = json.writer();
  }

  // TRACE: US-S2-F15-006 AC-S2-F15-006-02 AC-S2-F15-006-04 AC-S2-F15-006-05
  public Outcome prepare(UUID actor, UUID requestId, LocalDate month, Set<UUID> studentIds) {
    Objects.requireNonNull(actor);
    Objects.requireNonNull(month);
    var selected = Set.copyOf(studentIds);
    if (month.getDayOfMonth() != 1 || selected.isEmpty() || selected.size() > 250)
      throw new IllegalArgumentException("Invalid preparation month or selection");
    var ordered = selected.stream().sorted(Comparator.comparing(UUID::toString)).toList();
    var values = new ArrayList<String>();
    values.add(month.toString());
    ordered.forEach(id -> values.add(id.toString()));
    var requestedAt = clock.instant().truncatedTo(ChronoUnit.MICROS);
    var key =
        new FinanceRequest(
            actor,
            "BILLING_PREPARE_ADMITTED_V1",
            month.toString(),
            requestId,
            MonthlyChargeBasis.digest("F15-ADMITTED-PREPARE:v1", values),
            requestedAt);
    return transaction.execute(status -> {
      if (!TransactionSynchronizationManager.isActualTransactionActive()
          || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
        throw new IllegalStateException(
            "Preparation requires an authorized caller write transaction");
      var cached = claim.apply(key);
      if (cached.isPresent()) {
        Outcome original = Objects.requireNonNull(reader.readValue(cached.get()));
        if (!original.month().equals(month)
            || original.results().size() != selected.size()
            || !original.results().stream()
                .map(SavedPreview::studentAccountId)
                .collect(java.util.stream.Collectors.toSet())
                .equals(selected))
          throw new IllegalStateException("Invalid original prepared selection");
        return original;
      }
      var initial = read(month, selected);
      var pending = new LinkedHashSet<UUID>();
      for (var row : initial)
        if (row.state() == State.MISSING || row.state() == State.PREVIEW) {
          if (row.invoiceId() != null)
            throw new IllegalStateException("Original invoice requires linked adjustments");
          pending.add(row.studentAccountId());
        }
      var monthEnd = month.plusMonths(1).atStartOfDay(zone).toInstant();
      if (!pending.isEmpty() && requestedAt.isBefore(monthEnd))
        throw new IllegalArgumentException("Preparation requires an ended billing month");
      var calculations = new HashMap<UUID, MonthlyChargeAdmission.Calculation>();
      if (!pending.isEmpty())
        for (var c : List.copyOf(admit.apply(month, selected, Set.copyOf(pending)))) {
          if (!c.month().equals(month)
              || !pending.contains(c.studentId())
              || calculations.putIfAbsent(c.studentId(), c) != null)
            throw new IllegalStateException("Foreign or duplicate server preparation");
        }
      if (!calculations.keySet().equals(pending))
        throw new IllegalStateException("Missing server preparation");
      lockStudents.accept(selected);
      var guarded = read(month, selected);
      if (!ManageBillingIssueHandler.batchRevision(initial)
          .equals(ManageBillingIssueHandler.batchRevision(guarded)))
        throw new IllegalStateException("Preparation selection changed during source admission");
      var at = clock.instant().truncatedTo(ChronoUnit.MICROS);
      if (at.isBefore(requestedAt)
          || calculations.values().stream()
              .anyMatch(c -> c.calculatedAt().isAfter(at) || c.calculatedAt().isBefore(monthEnd)))
        throw new IllegalStateException("Invalid preparation source time");
      var previews = new ArrayList<Preview>();
      for (var id : ordered)
        if (pending.contains(id)) {
          var calculation = calculations.get(id);
          var proof = basis.evaluate(calculation);
          previews.add(
              new Preview(id, month, proof.previewJson(), calculation.coverageJson(), null));
        }
      var saved = new HashMap<UUID, SavedPreview>();
      if (!previews.isEmpty())
        for (var result : List.copyOf(save.apply(previews, actor, at))) {
          if (!pending.contains(result.studentAccountId())
              || !month.equals(result.billingMonth())
              || !"PREVIEW".equals(result.state())
              || result.preservedCompleted()
              || saved.putIfAbsent(result.studentAccountId(), result) != null)
            throw new IllegalStateException("Unexpected persisted preview outcome");
        }
      if (!saved.keySet().equals(pending))
        throw new IllegalStateException("Incomplete persisted preview mapping");
      for (var row : guarded)
        if (!pending.contains(row.studentAccountId()))
          saved.put(
              row.studentAccountId(),
              new SavedPreview(
                  row.resultId(),
                  row.studentAccountId(),
                  month,
                  row.revision(),
                  row.state().name(),
                  row.basisRevisionId(),
                  true));
      var finalSelection = read(month, selected);
      for (var row : finalSelection) {
        var result = saved.get(row.studentAccountId());
        if (!row.resultId().equals(result.resultId())
            || row.revision() != result.revision()
            || !row.basisRevisionId().equals(result.currentRevisionId())
            || !row.state().name().equals(result.state()))
          throw new IllegalStateException("Persisted preparation differs from current result");
      }
      var output =
          new Outcome(
              UUID.randomUUID(),
              month,
              ManageBillingIssueHandler.batchRevision(finalSelection),
              ordered.stream().map(saved::get).toList());
      // B-1: the batch and its cases, before the request completes, in the same transaction.
      retain.accept(
          new BillingBatchWriteRepository.Batch(
              output.batchId(),
              month,
              output.batchRevision(),
              actor,
              at,
              key,
              output.results().stream()
                  .map(r ->
                      new BillingBatchWriteRepository.Case(
                          r.studentAccountId(),
                          r.resultId(),
                          r.revision(),
                          r.currentRevisionId(),
                          r.state(),
                          r.preservedCompleted()))
                  .toList()));
      complete.accept(key, writer.writeValueAsString(output));
      return output;
    });
  }

  private List<Selection> read(LocalDate month, Set<UUID> students) {
    var rows = List.copyOf(selections.apply(month, students));
    if (rows.size() != students.size()
        || rows.stream()
            .anyMatch(
                r -> !r.billingMonth().equals(month) || !students.contains(r.studentAccountId()))
        || rows.stream().map(Selection::studentAccountId).distinct().count() != rows.size())
      throw new IllegalStateException("Incomplete or foreign preparation selection");
    return rows;
  }
}
