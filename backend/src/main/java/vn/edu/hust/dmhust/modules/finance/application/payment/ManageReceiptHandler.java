package vn.edu.hust.dmhust.modules.finance.application.payment;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectWriter;
import vn.edu.hust.dmhust.modules.finance.application.audit.FinanceAudit;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ReceiptVerificationReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPosting;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPostingCommand;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceRequest;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Claim;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.ClaimLocation;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Status;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceiptVerificationWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceiptVerificationWriteRepository.Action;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceiptVerificationWriteRepository.Observation;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceiptVerificationWriteRepository.Proof;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceiptVerificationWriteRepository.Receipt;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.RequestWriteRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.error.DomainException;

@Service
public final class ManageReceiptHandler {
  public record NewProof(
      UUID requestId,
      UUID exceptionId,
      UUID receivingAccountId,
      String canonicalBankId,
      LocalDate receivedDate,
      Instant receivedAt,
      String creditedCurrency,
      String creditedAmountVnd) {}

  public record ExistingProof(UUID requestId, UUID exceptionId) {}

  public record NewObservation(
      UUID requestId,
      String kind,
      String reason,
      UUID claimId,
      UUID receivingAccountId,
      LocalDate receivedDate,
      Instant receivedAt,
      String canonicalBankId,
      String creditedCurrency,
      String creditedAmount) {}

  public record Decision(Claim claim, UUID activePostingId, UUID receiptId) {}

  public record ExceptionItem(
      UUID id, Instant openedAt, String kind, UUID receiptId, String reason, UUID claimId) {}

  public record ExceptionPage(
      List<ExceptionItem> items, int page, int size, long totalElements, int totalPages) {
    public ExceptionPage {
      items = List.copyOf(items);
    }
  }

  private record Candidate(UUID receiptId, Proof proof, boolean retained) {}

  private interface ConfirmClaim {
    Claim apply(Claim claim, UUID actor, Instant at);
  }

  private static final Set<String> EXCEPTION_KINDS =
      Set.of("UNCLAIMED", "AMBIGUOUS", "SPLIT", "UNVERIFIED_ID", "UNVERIFIED_AMOUNT");

  private final TransactionTemplate transaction;
  private final FinanceActorGuard actors;
  private final StudentEligibility students;
  private final Function<UUID, Optional<ClaimLocation>> locateClaim;
  private final BiFunction<UUID, UUID, Optional<Claim>> lockClaim;
  private final ConfirmClaim confirmClaim;
  private final Function<UUID, Boolean> accountExists;
  private final Function<Proof, Boolean> matchesDestination;
  private final Function<UUID, Optional<Observation>> findObservation;
  private final Function<UUID, Optional<Observation>> lockObservation;
  private final Function<UUID, Optional<Receipt>> findReceipt;
  private final Function<UUID, Boolean> lockReceipt;
  private final Function<UUID, Boolean> hasPosting;
  private final InsertProof insertProof;
  private final OpenObservation openObservation;
  private final ResolveObservation resolveObservation;
  private final java.util.function.Consumer<Action> appendAction;

  private interface InsertProof {
    Optional<Receipt> apply(UUID id, Proof proof, UUID actor, Instant at);
  }

  private interface OpenObservation {
    Observation apply(
        UUID id,
        String kind,
        String reason,
        UUID claimId,
        UUID receiptId,
        Proof proof,
        UUID actor,
        Instant at);
  }

  private interface ResolveObservation {
    void apply(UUID observationId, UUID receiptId, UUID actor, Instant at);
  }

  private final ReceiptVerificationReadRepository queries;
  private final ReceiptPosting posting;
  private final RequestWriteRepository requests;
  private final AuditRecorder audit;
  private final Clock clock;
  private final ObjectWriter writer;
  private final tools.jackson.databind.ObjectReader decisionReader;
  private final tools.jackson.databind.ObjectReader exceptionReader;

  public ManageReceiptHandler(
      PlatformTransactionManager manager,
      FinanceActorGuard actors,
      StudentEligibility students,
      PaymentClaimWriteRepository claims,
      ReceiptVerificationWriteRepository receipts,
      ReceiptVerificationReadRepository queries,
      ReceiptPosting posting,
      RequestWriteRepository requests,
      AuditRecorder audit,
      Clock clock,
      ObjectMapper json) {
    transaction = new TransactionTemplate(manager);
    transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    this.actors = actors;
    this.students = students;
    locateClaim = claims::locateClaim;
    lockClaim = claims::lockOwnedClaim;
    confirmClaim = claims::confirm;
    accountExists = receipts::receivingAccountExists;
    matchesDestination = receipts::matchesEffectiveDestination;
    findObservation = receipts::findOpenObservation;
    lockObservation = receipts::lockOpenObservation;
    findReceipt = receipts::findReceipt;
    lockReceipt = receipts::lockReceipt;
    hasPosting = receipts::hasActivePosting;
    insertProof = receipts::insertReceipt;
    openObservation = receipts::open;
    resolveObservation = receipts::resolve;
    appendAction = receipts::appendConfirmation;
    this.queries = queries;
    this.posting = posting;
    this.requests = requests;
    this.audit = audit;
    this.clock = clock;
    decisionReader = json.readerFor(Decision.class);
    exceptionReader = json.readerFor(ExceptionItem.class);
    writer = json.writer();
  }

  // TRACE: US-S2-F16-004 AC-S2-F16-004-01 BR-S2-PAY-01 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F16-004 AC-S2-F16-004-03 BR-S2-PAY-01
  // TRACE: US-S2-F16-004 AC-S2-F16-004-04 BR-S2-PAY-01 BR-S2-PAY-02
  // TRACE: US-S2-F16-003 AC-S2-F16-003-03 BR-AUTH-03 BR-AUTH-04 BR-S2-PAY-02
  // TRACE: US-S2-F16-003 AC-S2-F16-003-04 BR-S2-PAY-01 BR-S2-PAY-02
  // TRACE: US-S2-F16-005 AC-S2-F16-005-03 BR-S2-PAY-01
  public Decision confirm(UUID claimId, NewProof input, byte[] pdf) {
    actors.requirePreflight(Operation.FINANCE_PAYMENT_REVIEW);
    if (input.creditedAmountVnd() == null || !input.creditedAmountVnd().matches("[1-9][0-9]{0,27}"))
      throw invalid();
    validatePdf(pdf);
    var proof =
        proof(
            input.receivingAccountId(),
            input.canonicalBankId(),
            input.receivedDate(),
            input.receivedAt(),
            input.creditedCurrency(),
            input.creditedAmountVnd(),
            pdf);
    if (!complete(proof)) throw invalid();
    return post(
        claimId,
        input.requestId(),
        input.exceptionId(),
        List.of(claimId, input, digest(pdf)),
        proof);
  }

  // TRACE: US-S2-F16-004 AC-S2-F16-004-02 BR-S2-PAY-01 BR-S2-PAY-02
  public Decision confirm(UUID claimId, ExistingProof input) {
    if (input.exceptionId() == null) throw invalid();
    return post(claimId, input.requestId(), input.exceptionId(), List.of(claimId, input), null);
  }

  private Decision post(
      UUID claimId, UUID requestId, UUID exceptionId, Object payload, Proof newProof) {
    return execute(() -> {
      UUID actor = actors.requireMutation(Operation.FINANCE_PAYMENT_REVIEW);
      var target = locateClaim.apply(claimId).orElseThrow(ManageReceiptHandler::hidden);
      if (students.readLocked(target.studentId()).subject() != StudentEligibility.Subject.STUDENT)
        throw conflict();
      var now = now();
      var request = request(actor, "F16_CONFIRM_RECEIPT", requestId, payload, now);
      var replay = requests.claim(request);
      if (replay.isPresent()) return decisionReader.readValue(replay.get());
      Observation observation =
          exceptionId == null
              ? null
              : findObservation.apply(exceptionId).orElseThrow(ManageReceiptHandler::hidden);
      var candidate = candidate(observation, newProof);
      if (!complete(candidate.proof())) throw conflict();
      UUID action = UUID.randomUUID();
      var command =
          new ReceiptPostingCommand(
              action,
              candidate.receiptId(),
              ReceiptPostingCommand.Action.CONFIRM,
              Optional.empty(),
              Optional.of(target.invoiceId()),
              candidate.proof().amount().toBigIntegerExact(),
              ReceiptVerificationWriteRepository.UNPOSTED_REVISION,
              Optional.empty(),
              new ReceiptPostingCommand.TrustedActor(actor, now));

      var lockedClaim = new AtomicReference<Claim>();
      var result =
          posting.apply(
              command,
              (receiptId, revision) -> {
                if (!candidate.receiptId().equals(receiptId)
                    || !ReceiptVerificationWriteRepository.UNPOSTED_REVISION.equals(revision)
                    || !matchesDestination.apply(candidate.proof())) throw conflict();
                if (observation != null) {
                  var locked =
                      lockObservation
                          .apply(observation.id())
                          .orElseThrow(ManageReceiptHandler::conflict);
                  if (locked.claimId() != null && !locked.claimId().equals(claimId))
                    throw conflict();
                }
                if (candidate.retained()) {
                  if (!lockReceipt.apply(receiptId) || hasPosting.apply(receiptId))
                    throw conflict();
                } else if (insertProof.apply(receiptId, candidate.proof(), actor, now).isEmpty()) {
                  throw conflict();
                }
                var pending =
                    lockClaim
                        .apply(claimId, target.studentId())
                        .orElseThrow(ManageReceiptHandler::hidden);
                if (pending.status() != Status.PENDING
                    || !pending.invoiceId().equals(target.invoiceId())) throw conflict();
                lockedClaim.set(pending);
              });

      var confirmed =
          confirmClaim.apply(Objects.requireNonNull(lockedClaim.get()), actor, result.postedAt());
      appendAction.accept(
          new Action(
              action,
              candidate.receiptId(),
              claimId,
              target.invoiceId(),
              candidate.proof().amount().toBigIntegerExact(),
              actor,
              result.ledgerRevision(),
              result.postedAt()));
      if (observation != null)
        resolveObservation.apply(observation.id(), candidate.receiptId(), actor, result.postedAt());
      record(
          actor,
          "PAYMENT_CLAIM_CONFIRMED",
          "PAYMENT_CLAIM",
          claimId.toString(),
          Map.of("status", "PENDING"),
          Map.of("status", "CONFIRMED", "actionId", action));
      var decision = new Decision(confirmed, action, candidate.receiptId());
      requests.complete(request, writer.writeValueAsString(decision));
      return decision;
    });
  }

  private Candidate candidate(Observation observation, Proof newProof) {
    if (observation == null) return new Candidate(UUID.randomUUID(), newProof, false);
    if ("SPLIT".equals(observation.kind())) throw conflict();
    if (observation.receiptId() != null) {
      Receipt stored =
          findReceipt.apply(observation.receiptId()).orElseThrow(ManageReceiptHandler::conflict);
      if (newProof != null && !sameProof(stored.proof(), newProof)) throw conflict();
      if (newProof == null && !Set.of("UNCLAIMED", "REVERSED").contains(observation.kind()))
        throw conflict();
      return new Candidate(stored.id(), stored.proof(), true);
    }
    if (newProof == null) throw conflict();
    var observed = observation.proof();
    if (observed.accountId() != null && !observed.accountId().equals(newProof.accountId())
        || observed.receivedDate() != null
            && !observed.receivedDate().equals(newProof.receivedDate())
        || observed.canonicalBankId() != null
            && !"UNVERIFIED_ID".equals(observation.kind())
            && !observed.canonicalBankId().equals(newProof.canonicalBankId())) throw conflict();
    return new Candidate(UUID.randomUUID(), newProof, false);
  }

  // TRACE: US-S2-F16-004 AC-S2-F16-004-02 BR-S2-PAY-01 BR-S2-PAY-02
  public ExceptionItem register(NewObservation input, byte[] pdf) {
    actors.requirePreflight(Operation.FINANCE_PAYMENT_REVIEW);
    validatePdf(pdf);
    if (!EXCEPTION_KINDS.contains(input.kind())
        || input.reason() == null
        || input.reason().isBlank()
        || input.reason().indexOf(0) >= 0) throw invalid();
    var proof =
        proof(
            input.receivingAccountId(),
            input.canonicalBankId(),
            input.receivedDate(),
            input.receivedAt(),
            input.creditedCurrency(),
            input.creditedAmount(),
            pdf);
    return execute(() -> {
      UUID actor = actors.requireMutation(Operation.FINANCE_PAYMENT_REVIEW);
      var target =
          input.claimId() == null
              ? null
              : locateClaim.apply(input.claimId()).orElseThrow(ManageReceiptHandler::hidden);
      if (target != null) students.readLocked(target.studentId());
      var at = now();
      var key =
          request(
              actor,
              "F16_REGISTER_RECEIPT_EXCEPTION",
              input.requestId(),
              List.of(input, digest(pdf)),
              at);
      var replay = requests.claim(key);
      if (replay.isPresent()) return exceptionReader.readValue(replay.get());
      if (proof.accountId() != null && !accountExists.apply(proof.accountId())) throw invalid();
      UUID receiptId = null;
      if (complete(proof)
          && !input.kind().startsWith("UNVERIFIED")
          && matchesDestination.apply(proof)) {
        receiptId =
            insertProof
                .apply(UUID.randomUUID(), proof, actor, at)
                .orElseThrow(ManageReceiptHandler::conflict)
                .id();
      }
      var observation =
          openObservation.apply(
              UUID.randomUUID(),
              input.kind(),
              input.reason(),
              input.claimId(),
              receiptId,
              proof,
              actor,
              at);
      record(
          actor,
          "RECEIPT_EXCEPTION_OPENED",
          "RECEIPT_EXCEPTION",
          observation.id().toString(),
          Map.of(),
          Map.of("kind", observation.kind()));
      var response = view(observation);
      requests.complete(key, writer.writeValueAsString(response));
      return response;
    });
  }

  // TRACE: US-S2-F16-004 AC-S2-F16-004-02 BR-S2-PAY-01 BR-S2-PAY-02
  public ExceptionPage exceptions(int page, int size, String sort) {
    actors.requireRead(Operation.FINANCE_PAYMENT_REVIEW);
    var result = queries.listOpen(page, size, sort);
    return new ExceptionPage(
        result.items().stream().map(ManageReceiptHandler::view).toList(),
        result.page(),
        result.size(),
        result.totalElements(),
        result.totalPages());
  }

  // TRACE: US-S2-F16-004 AC-S2-F16-004-01 BR-S2-PAY-01 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F16-006 AC-S2-F16-006-03 BR-AUTH-04 BR-S2-NOT-02
  public byte[] evidence(UUID receiptId) {
    actors.requireRead(Operation.FINANCE_PAYMENT_REVIEW);
    return queries.bankEvidence(receiptId).orElseThrow(ManageReceiptHandler::hidden);
  }

  private static ExceptionItem view(Observation row) {
    return new ExceptionItem(
        row.id(), row.openedAt(), row.kind(), row.receiptId(), row.reason(), row.claimId());
  }

  private static boolean sameProof(Proof retained, Proof supplied) {
    return Objects.equals(retained.accountId(), supplied.accountId())
        && Objects.equals(retained.canonicalBankId(), supplied.canonicalBankId())
        && Objects.equals(retained.receivedDate(), supplied.receivedDate())
        && Objects.equals(retained.receivedAt(), supplied.receivedAt())
        && Objects.equals(retained.currency(), supplied.currency())
        && retained.amount().compareTo(supplied.amount()) == 0
        && Arrays.equals(retained.pdf(), supplied.pdf());
  }

  private Proof proof(
      UUID account,
      String code,
      LocalDate date,
      Instant at,
      String currency,
      String amount,
      byte[] pdf) {
    if (code != null
        && (code.isBlank()
            || code.indexOf(0) >= 0
            || code.getBytes(StandardCharsets.UTF_8).length > 2048)) throw invalid();
    if (at != null
        && (date == null
            || !LocalDate.ofInstant(at, FinanceAudit.BUSINESS_ZONE).equals(date)
            || at.getNano() % 1000 != 0
            || at.isAfter(clock.instant()))) throw invalid();
    if (date != null
        && date.isAfter(LocalDate.ofInstant(clock.instant(), FinanceAudit.BUSINESS_ZONE)))
      throw invalid();
    if (currency != null && (currency.isBlank() || currency.indexOf(0) >= 0)) throw invalid();
    if (amount != null && (amount.length() > 128 || !amount.matches("[0-9]+(\\.[0-9]+)?")))
      throw invalid();
    return new Proof(
        account, code, date, at, currency, amount == null ? null : new BigDecimal(amount), pdf);
  }

  private static boolean complete(Proof proof) {
    return proof != null
        && proof.accountId() != null
        && proof.canonicalBankId() != null
        && proof.receivedDate() != null
        && "VND".equals(proof.currency())
        && proof.amount() != null
        && proof.amount().signum() > 0
        && proof.amount().stripTrailingZeros().scale() <= 0
        && proof.amount().compareTo(new BigDecimal(ReceiptPostingCommand.MONEY_LIMIT)) < 0;
  }

  private static void validatePdf(byte[] pdf) {
    if (pdf.length > 5_000_000)
      throw new PaymentClaimEvidenceValidator.Rejected(
          PaymentClaimEvidenceValidator.Reason.TOO_LARGE);
    new PaymentClaimEvidenceValidator().validate("application/pdf", pdf);
  }

  private Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }

  private FinanceRequest request(
      UUID actor, String operation, UUID id, Object payload, Instant at) {
    if (id == null) throw invalid();
    return new FinanceRequest(
        actor, operation, "dormitory", id, digest(writer.writeValueAsBytes(payload)), at);
  }

  private <T> T execute(Supplier<T> operation) {
    try {
      return Objects.requireNonNull(transaction.execute(status -> operation.get()));
    } catch (InvalidDataAccessApiUsageException | IllegalArgumentException failure) {
      var cause =
          failure instanceof InvalidDataAccessApiUsageException ? failure.getCause() : failure;
      if (cause instanceof IllegalArgumentException invalid
          && "IDEMPOTENCY_CONFLICT".equals(invalid.getMessage()))
        throw DomainException.conflict("IDEMPOTENCY_CONFLICT", "Request ID already used.");
      throw failure;
    }
  }

  static String digest(byte[] value) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value));
    } catch (NoSuchAlgorithmException failure) {
      throw new IllegalStateException("SHA-256 unavailable", failure);
    }
  }

  private static DomainException invalid() {
    return DomainException.validation(List.of());
  }

  private static DomainException conflict() {
    return DomainException.conflict(
        "RECEIPT_POSTING_CONFLICT", "The receipt or claim cannot be confirmed.");
  }

  private static DomainException hidden() {
    return DomainException.notFound("PAYMENT_RESOURCE_NOT_FOUND", "Resource not found.");
  }

  private void record(
      UUID actor,
      String event,
      String type,
      String id,
      Map<String, Object> before,
      Map<String, Object> after) {
    audit.record(
        AuditEntry.byUser(actor, event, type, id, before, after)
            .withContext(FinanceAudit.STAFF_CONTEXT));
  }
}
