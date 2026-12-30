package vn.edu.hust.dmhust.modules.finance.application.payment;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectReader;
import tools.jackson.databind.ObjectWriter;
import vn.edu.hust.dmhust.modules.finance.application.audit.FinanceAudit;
import vn.edu.hust.dmhust.modules.finance.application.port.read.InvoiceReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ReceiptActionReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.contract.PostingResult;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptLock;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPosting;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPostingCommand;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPostingCommand.Action;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceRequest;
import vn.edu.hust.dmhust.modules.finance.domain.InvoiceIdentity;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.InvoiceWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Kind;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Outcome;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Posting;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Stream;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.RequestWriteRepository;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * C's side of {@link ReceiptPosting} (S2-F15 receipt-posting-handoff-v1, record 29 P-1 to P-7).
 *
 * <p>Order inside the caller's transaction: replay claim ({@code finance_request}) → billing guard
 * of every invoice owner → invoice rows → F16's {@link ReceiptLock} once → validation against the
 * locked ledger → one publication (fence last) → audit → replay completion. RECEIPT rows are
 * negative and REVERSAL rows positive, both with {@code source_id = actionId}, so the posted
 * balance (per-invoice credit, no cross-invoice offset) reflects the action from its own ledger
 * revision on.
 */
public final class ManageReceiptPostingHandler implements ReceiptPosting {
  /** Record type and reference of every outcome and audit entry: the F16 posting action. */
  public static final String RECORD_TYPE = FinanceAudit.TARGET_PAYMENT_ACTION;

  public static final String CONFIRMED = "PAYMENT_CLAIM_CONFIRMED";
  public static final String CORRECTED = "PAYMENT_POSTING_CORRECTED";
  public static final String READINESS = "FINANCIAL_READINESS_CHANGED";

  /**
   * The completed replay response. {@code correctsActionId} sits at the top level under {@link
   * ReceiptActionReadRepository#CORRECTS_FIELD}; earlier corrections are found from F16's action
   * rows.
   */
  public record Recorded(PostingResult result, Action action, UUID correctsActionId) {
    public Recorded {
      Objects.requireNonNull(result);
      Objects.requireNonNull(action);
    }
  }

  private final TransactionTemplate transaction;
  private final Clock clock;
  private final RequestWriteRepository requests;
  private final InvoiceReadRepository invoices;
  private final FinanceBillingGuard billingGuard;
  private final InvoiceWriteRepository invoiceLocks;
  private final ReceiptActionReadRepository actions;
  private final PublicationWriteRepository publication;
  private final Consumer<AuditEntry> audit;
  private final ObjectReader reader;
  private final ObjectWriter writer;

  public ManageReceiptPostingHandler(
      PlatformTransactionManager manager,
      Clock clock,
      RequestWriteRepository requests,
      InvoiceReadRepository invoices,
      FinanceBillingGuard billingGuard,
      InvoiceWriteRepository invoiceLocks,
      ReceiptActionReadRepository actions,
      PublicationWriteRepository publication,
      ObjectMapper json,
      Consumer<AuditEntry> audit) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_MANDATORY);
    this.clock = Objects.requireNonNull(clock);
    this.requests = Objects.requireNonNull(requests);
    this.invoices = Objects.requireNonNull(invoices);
    this.billingGuard = Objects.requireNonNull(billingGuard);
    this.invoiceLocks = Objects.requireNonNull(invoiceLocks);
    this.actions = Objects.requireNonNull(actions);
    this.publication = Objects.requireNonNull(publication);
    this.audit = Objects.requireNonNull(audit);
    reader =
        Objects.requireNonNull(json)
            .readerFor(Recorded.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    writer = json.writer();
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-01 BR-S2-PAY-02 US-S2-F15-007 AC-S2-F15-007-04
  // TRACE: US-S2-F15-009 AC-S2-F15-009-03 US-S2-F15-010 AC-S2-F15-010-01
  // TRACE: US-S2-F16-006 AC-S2-F16-006-02 BR-S2-NOT-01 BR-S2-NOT-02
  // TRACE: US-S2-F16-006 AC-S2-F16-006-03 BR-AUTH-04 BR-S2-NOT-02
  @Override
  public PostingResult apply(ReceiptPostingCommand command, ReceiptLock lockReceipt) {
    Objects.requireNonNull(command);
    Objects.requireNonNull(lockReceipt);
    var at = clock.instant().truncatedTo(ChronoUnit.MICROS);
    if (command.actor().checkedAt().isAfter(clock.instant()))
      throw new IllegalArgumentException("Receipt posting authorization is from the future");
    var actor = command.actor().accountId();
    var key =
        new FinanceRequest(
            actor,
            ReceiptActionReadRepository.OPERATION,
            command.receiptId().toString(),
            command.actionId(),
            digest(command),
            at);
    return transaction.execute(status -> {
      if (!TransactionSynchronizationManager.isActualTransactionActive()
          || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
        throw new IllegalStateException("Receipt posting requires the caller's write transaction");
      Optional<String> replay;
      try {
        replay = requests.claim(key);
      } catch (RuntimeException changed) {
        // The request adapter refuses a changed payload under the same key; the repository proxy
        // may wrap that refusal in a data-access exception.
        if (!changedPayload(changed)) throw changed;
        throw conflict(
            "IDEMPOTENCY_CONFLICT", "The posting action was recorded with another payload");
      }
      if (replay.isPresent()) {
        Recorded original = Objects.requireNonNull(reader.readValue(replay.get()));
        if (!original.result().actionId().equals(command.actionId())
            || !original.result().receiptId().equals(command.receiptId())
            || original.action() != command.action())
          throw new IllegalStateException("Invalid original receipt posting snapshot");
        return original.result();
      }

      var involved = new LinkedHashMap<UUID, InvoiceIdentity>();
      for (UUID invoiceId : invoiceIds(command)) {
        involved.put(
            invoiceId,
            invoices
                .identify(invoiceId)
                .orElseThrow(() ->
                    conflict("RECEIPT_POSTING_CONFLICT", "The invoice is not an issued invoice")));
      }
      var students = new LinkedHashSet<UUID>();
      involved.values().forEach(id -> students.add(id.studentAccountId()));
      billingGuard.lock(Set.copyOf(students));
      invoiceLocks.lock(Set.copyOf(involved.values()));

      lockReceipt.lockAndRecheck(command.receiptId(), command.expectedReceiptRevision());

      if (actions.posted(command.actionId()))
        throw conflict(
            "IDEMPOTENCY_CONFLICT", "The posting action was recorded with another payload");
      BigInteger effectiveBefore = null;
      if (command.action() != Action.CONFIRM) {
        var source = command.sourceInvoiceId().orElseThrow();
        var corrected = command.correctsActionId().orElseThrow();
        effectiveBefore =
            actions
                .stillEffective(command.receiptId(), corrected, source)
                .orElseThrow(() ->
                    conflict(
                        "RECEIPT_POSTING_CONFLICT",
                        "The corrected action is not a posted receipt of this receipt on the source"
                            + " invoice"));
        if (effectiveBefore.compareTo(command.amountVnd()) < 0)
          throw conflict(
              "RECEIPT_POSTING_CONFLICT",
              "The correction exceeds the still-effective amount of the corrected action");
      }

      var postings = new ArrayList<Posting>(2);
      command
          .sourceInvoiceId()
          .ifPresent(source ->
              postings.add(
                  new Posting(
                      UUID.randomUUID(),
                      source,
                      Kind.REVERSAL,
                      command.amountVnd(),
                      command.actionId(),
                      actor)));
      command
          .targetInvoiceId()
          .ifPresent(target ->
              postings.add(
                  new Posting(
                      UUID.randomUUID(),
                      target,
                      Kind.RECEIPT,
                      command.amountVnd().negate(),
                      command.actionId(),
                      actor)));
      var notice = command.action() == Action.CONFIRM ? CONFIRMED : CORRECTED;
      var outcomes = new ArrayList<Outcome>(students.size() * 2);
      for (UUID student : students) {
        // One notice and one readiness signal per invoice owner the action touched (P-4, P-7).
        outcomes.add(outcome(command, student, student, "STUDENT", notice, Stream.NOTICE));
        outcomes.add(outcome(command, student, null, "ACCOMMODATION", READINESS, Stream.READINESS));
      }

      var published = publication.publish(postings, outcomes, at);
      var result =
          new PostingResult(
              command.actionId(),
              command.receiptId(),
              published.revision(),
              published.postedAt(),
              new BalanceReference(published.postedAt(), published.revision()),
              postings.stream().map(Posting::id).toList(),
              involved.keySet(),
              students);
      audit.accept(auditEntry(command, effectiveBefore, result));
      requests.complete(
          key,
          writer.writeValueAsString(
              new Recorded(result, command.action(), command.correctsActionId().orElse(null))));
      return result;
    });
  }

  private static List<UUID> invoiceIds(ReceiptPostingCommand command) {
    var ids = new ArrayList<UUID>(2);
    command.sourceInvoiceId().ifPresent(ids::add);
    command.targetInvoiceId().ifPresent(ids::add);
    return ids;
  }

  private static Outcome outcome(
      ReceiptPostingCommand command,
      UUID student,
      UUID recipient,
      String audience,
      String type,
      Stream stream) {
    // source_revision names the owner so a MOVE between two students keeps one row per owner under
    // uq_finance_outcome_no_recipient (source_id, source_revision, type, audience).
    return new Outcome(
        UUID.randomUUID(),
        command.actionId(),
        student.toString(),
        student,
        recipient,
        audience,
        type,
        stream,
        null,
        RECORD_TYPE,
        command.actionId().toString());
  }

  private static AuditEntry auditEntry(
      ReceiptPostingCommand command, BigInteger effectiveBefore, PostingResult result) {
    var corrects = command.correctsActionId().orElse(null);
    return FinanceAudit.byFinanceStaff(
        command.actor().accountId(),
        command.action() == Action.CONFIRM
            ? FinanceAudit.PAYMENT_POSTED
            : FinanceAudit.PAYMENT_POSTING_CORRECTED,
        FinanceAudit.TARGET_PAYMENT_ACTION,
        command.actionId(),
        corrects == null
            ? FinanceAudit.values()
            : FinanceAudit.values(
                "correctsActionId", corrects,
                "sourceInvoiceId", command.sourceInvoiceId().orElseThrow(),
                "effectiveBefore", effectiveBefore),
        FinanceAudit.values(
            "receiptId", command.receiptId(),
            "action", command.action().name(),
            "amountVnd", command.amountVnd(),
            "sourceInvoiceId", command.sourceInvoiceId().orElse(null),
            "targetInvoiceId", command.targetInvoiceId().orElse(null),
            "correctsActionId", corrects,
            "ledgerRevision", result.ledgerRevision()),
        null,
        null);
  }

  private static boolean changedPayload(Throwable error) {
    for (Throwable t = error; t != null; t = t.getCause())
      if (t instanceof IllegalArgumentException && "IDEMPOTENCY_CONFLICT".equals(t.getMessage()))
        return true;
    return false;
  }

  private static DomainException conflict(String code, String message) {
    return DomainException.conflict(code, message);
  }

  /** Stable action inputs and actor identity; never {@code actor.checkedAt} (handoff §2). */
  static String digest(ReceiptPostingCommand c) {
    var payload = new StringBuilder("F15-RECEIPT-POSTING:v1");
    line(payload, c.actionId().toString());
    line(payload, c.receiptId().toString());
    line(payload, c.action().name());
    line(payload, c.sourceInvoiceId().map(UUID::toString).orElse("-"));
    line(payload, c.targetInvoiceId().map(UUID::toString).orElse("-"));
    line(payload, c.amountVnd().toString());
    line(payload, c.expectedReceiptRevision());
    line(payload, c.correctsActionId().map(UUID::toString).orElse("-"));
    line(payload, c.actor().accountId().toString());
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256")
                  .digest(payload.toString().getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException error) {
      throw new IllegalStateException("SHA-256 unavailable", error);
    }
  }

  private static void line(StringBuilder payload, String value) {
    payload.append('\n').append(value.length()).append(':').append(value);
  }
}
