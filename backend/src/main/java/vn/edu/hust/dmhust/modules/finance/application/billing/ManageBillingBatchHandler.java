package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.security.access.AccessDeniedException;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.input.FinanceJsonBody;
import vn.edu.hust.dmhust.modules.finance.application.port.read.BillingBatchReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssuePolicy;
import vn.edu.hust.dmhust.modules.identity.contract.AccountStatusQuery;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;
import vn.edu.hust.dmhust.platform.persistence.ContentionRetry;

/**
 * HTTP entry of the billing-batch commands. Each one admits the actor's Finance permission before
 * it reads the body, then in one transaction re-checks the actor under its account lock, parses,
 * takes the selected students' account locks in ascending order, and runs the existing preparer or
 * issuer, which own the request replay, guards, fresh server calculation and publication. Every
 * failure rolls the whole command back.
 */
public final class ManageBillingBatchHandler {
  /** A parsed {@code BatchCreate}. */
  public record PrepareDraft(UUID requestId, LocalDate billingMonth, Set<UUID> students) {
    public PrepareDraft {
      Objects.requireNonNull(requestId);
      Objects.requireNonNull(billingMonth);
      students = Set.copyOf(students);
    }
  }

  /** A parsed {@code IssueBatch} for the batch in the path. */
  public record IssueDraft(
      UUID requestId, UUID batchId, String expectedRevision, LocalDate dueDate) {
    public IssueDraft {
      Objects.requireNonNull(requestId);
      Objects.requireNonNull(batchId);
      Objects.requireNonNull(expectedRevision);
      Objects.requireNonNull(dueDate);
    }
  }

  private final ContentionRetry transactions;
  private final FinanceActorGuard actors;
  private final AccountStatusQuery accounts;
  private final ManageBillingPrepareHandler preparer;
  private final ManageBillingIssueHandler issuer;
  private final BillingBatchReadRepository batches;
  private final BillingBatchProjection projection;

  public ManageBillingBatchHandler(
      ContentionRetry transactions,
      FinanceActorGuard actors,
      AccountStatusQuery accounts,
      ManageBillingPrepareHandler preparer,
      ManageBillingIssueHandler issuer,
      BillingBatchReadRepository batches,
      BillingBatchProjection projection) {
    this.transactions = Objects.requireNonNull(transactions);
    this.actors = Objects.requireNonNull(actors);
    this.accounts = Objects.requireNonNull(accounts);
    this.preparer = Objects.requireNonNull(preparer);
    this.issuer = Objects.requireNonNull(issuer);
    this.batches = Objects.requireNonNull(batches);
    this.projection = Objects.requireNonNull(projection);
  }

  // TRACE: US-S2-F15-001 AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-001 AC-S2-F15-001-02 AC-S2-F15-001-05
  // TRACE: US-S2-F15-006 AC-S2-F15-006-01 AC-S2-F15-006-02 AC-S2-F15-006-05
  public BillingBatchResult prepare(
      FinanceJsonBody.Body body, Function<String, PrepareDraft> parser) {
    UUID admitted = actors.requirePreflight(Operation.FINANCE_BILLING_PREPARE);
    String text = FinanceJsonBody.read(body);
    return run(() ->
        transactions.execute(status -> {
          UUID actor = actors.requireMutation(Operation.FINANCE_BILLING_PREPARE);
          if (!admitted.equals(actor))
            throw new AccessDeniedException("Billing actor changed during IO");
          var draft = Objects.requireNonNull(parser.apply(text));
          if (draft.billingMonth().getDayOfMonth() != 1) throw invalid("billingMonth");
          if (draft.students().isEmpty() || draft.students().size() > 250)
            throw invalid("studentAccountIds");
          lockStudents(draft.students());
          var outcome =
              preparer.prepare(actor, draft.requestId(), draft.billingMonth(), draft.students());
          var batch =
              batches
                  .find(outcome.batchId())
                  .orElseThrow(() -> new IllegalStateException("Prepared batch was not retained"));
          return projection.project(batch);
        }));
  }

  // TRACE: US-S2-F15-001 AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-001 AC-S2-F15-001-02 AC-S2-F15-001-05
  // TRACE: US-S2-F15-006 AC-S2-F15-006-01 AC-S2-F15-006-02 AC-S2-F15-006-04
  // TRACE: US-S2-F15-006 AC-S2-F15-006-03 BR-RT-03 BR-RM-55
  // TRACE: US-S2-F15-006 AC-S2-F15-006-05 AC-S2-F15-006-06 BR-S2-NOT-01
  public BillingBatchIssueResult issue(
      FinanceJsonBody.Body body, Function<String, IssueDraft> parser) {
    UUID admitted = actors.requirePreflight(Operation.FINANCE_BILLING_ISSUE);
    String text = FinanceJsonBody.read(body);
    return run(() ->
        transactions.execute(status -> {
          UUID actor = actors.requireMutation(Operation.FINANCE_BILLING_ISSUE);
          if (!admitted.equals(actor))
            throw new AccessDeniedException("Billing actor changed during IO");
          var draft = Objects.requireNonNull(parser.apply(text));
          var batch = batches.find(draft.batchId()).orElseThrow(DomainException::notFound);
          if (!batch.revision().equals(draft.expectedRevision()))
            throw DomainException.conflict(
                "REVISION_CONFLICT", "The batch revision is not the one prepared.");
          var selected = new HashMap<UUID, UUID>();
          for (var c : batch.cases()) selected.put(c.studentAccountId(), c.preparedRevisionId());
          lockStudents(selected.keySet());
          var outcome =
              issuer.issue(
                  actor,
                  draft.requestId(),
                  batch.billingMonth(),
                  draft.dueDate(),
                  draft.expectedRevision(),
                  selected);
          var invoices = new ArrayList<UUID>();
          var noCharge = new ArrayList<UUID>();
          for (var item : outcome.items())
            if (item.invoiceId() != null) invoices.add(item.invoiceId());
            else if (item.action() != BillingIssuePolicy.Action.ISSUE)
              noCharge.add(item.resultId());
          return new BillingBatchIssueResult(
              batch.id(), draft.expectedRevision(), invoices, noCharge);
        }));
  }

  /** The selected students' accounts, shared and in ascending order; unknown ones are hidden. */
  private void lockStudents(Set<UUID> students) {
    var locked = accounts.lockAllForShare(students);
    for (var id : students) {
      var status = locked.get(id);
      if (status == null || status.classification() != Classification.STUDENT)
        throw DomainException.notFound();
    }
  }

  private interface Command<T> {
    T run();
  }

  private static <T> T run(Command<T> command) {
    try {
      return command.run();
    } catch (InvalidDataAccessApiUsageException translated) {
      if (translated.getCause() instanceof RuntimeException cause) throw map(cause, translated);
      throw translated;
    } catch (IllegalArgumentException | IllegalStateException failure) {
      throw map(failure, failure);
    }
  }

  /** Safe codes for the business refusals the preparer and issuer raise; anything else is 500. */
  private static RuntimeException map(RuntimeException cause, RuntimeException original) {
    var message = String.valueOf(cause.getMessage());
    if (message.equals("IDEMPOTENCY_CONFLICT"))
      return DomainException.conflict(
          "IDEMPOTENCY_CONFLICT", "This request id was used with another payload.");
    if (message.equals("Preparation requires an ended billing month")
        || message.equals("Admission requires an ended billing month")
        || message.equals("Month has not ended")) return invalid("billingMonth");
    if (message.equals("Due date precedes issuance")
        || message.equals("Due date precedes actual issuance date")) return invalid("dueDate");
    if (message.equals("Invalid preparation month or selection")
        || message.equals("Invalid issue selection or revision")) return invalid("body");
    if (message.equals("Stale billing batch")
        || message.equals("Stale selected preview revision")
        || message.equals("Missing, stale or already issued preview")
        || message.equals("Effective housing changed during issuance")
        || message.equals("Billing batch not ready: STALE_BATCH")
        || message.equals("Billing batch not ready: STALE_PREVIEW"))
      return DomainException.conflict(
          "REVISION_CONFLICT", "The batch or its sources changed; prepare it again.");
    if (message.startsWith("Billing batch not ready: ")
        || message.equals("Missing prepared month result")
        || message.equals("Original invoice requires linked adjustments"))
      return DomainException.conflict(
          "BILLING_BATCH_NOT_READY", "Every selected case must be complete before issue.");
    if (message.equals("Billing selection changed during source admission")
        || message.equals("Preparation selection changed during source admission")
        || message.equals("Publication advanced after invoice forecast; retry full batch"))
      return DomainException.conflict(
          "CONCURRENT_RETRY", "Another billing command changed the selection; retry.");
    return original;
  }

  private static DomainException invalid(String field) {
    return DomainException.validation(
        List.of(new ValidationError(field, "INVALID", "Invalid " + field + ".")));
  }
}
