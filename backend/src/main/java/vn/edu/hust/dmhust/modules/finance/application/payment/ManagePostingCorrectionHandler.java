package vn.edu.hust.dmhust.modules.finance.application.payment;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectReader;
import tools.jackson.databind.ObjectWriter;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPosting;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPostingCommand;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPostingCommand.TrustedActor;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceRequest;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Claim;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.ClaimLocation;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Status;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PostingCorrectionWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceiptVerificationWriteRepository.Action;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.RequestWriteRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.platform.error.DomainException;

@Service
public final class ManagePostingCorrectionHandler {
  public record Correction(
      UUID originalPostingId,
      UUID reversalPostingId,
      UUID correctedPostingId,
      UUID exceptionId,
      UUID receiptId,
      Instant recordedAt) {}

  private record Command(UUID postingId, UUID requestId, String reason, UUID targetClaimId) {}

  private final TransactionTemplate transaction;
  private final FinanceActorGuard actors;
  private final StudentEligibility students;
  private final Function<UUID, Optional<ClaimLocation>> locateClaim;
  private final BiFunction<UUID, UUID, Optional<Claim>> lockClaim;
  private final ConfirmClaim confirmClaim;
  private final Function<UUID, Optional<Action>> findAction;
  private final Predicate<Action> lockActive;
  private final AppendCorrection appendCorrection;

  private interface ConfirmClaim {
    Claim apply(Claim claim, UUID actor, Instant at);
  }

  private interface AppendCorrection {
    void apply(Action source, Action correction, String reason, UUID exceptionId);
  }

  private final ReceiptPosting posting;
  private final RequestWriteRepository requests;
  private final Clock clock;
  private final ObjectReader reader;
  private final ObjectWriter writer;

  public ManagePostingCorrectionHandler(
      PlatformTransactionManager manager,
      FinanceActorGuard actors,
      StudentEligibility students,
      PaymentClaimWriteRepository claims,
      PostingCorrectionWriteRepository corrections,
      ReceiptPosting posting,
      RequestWriteRepository requests,
      Clock clock,
      ObjectMapper json) {
    transaction = new TransactionTemplate(manager);
    transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    this.actors = actors;
    this.students = students;
    locateClaim = claims::locateClaim;
    lockClaim = claims::lockOwnedClaim;
    confirmClaim = claims::confirm;
    findAction = corrections::findAction;
    lockActive = corrections::lockActive;
    appendCorrection = corrections::appendCorrection;
    this.posting = posting;
    this.requests = requests;
    this.clock = clock;
    reader = json.readerFor(Correction.class);
    writer = json.writer();
  }

  // TRACE: US-S2-F16-005 AC-S2-F16-005-01 BR-S2-PAY-01 BR-AUTH-03 BR-AUTH-04
  // TRACE: US-S2-F16-005 AC-S2-F16-005-02 AC-S2-F16-005-03 BR-S2-PAY-01
  public Correction correct(UUID postingId, UUID requestId, String reason, UUID targetClaimId) {
    if (requestId == null || reason == null || reason.isBlank() || reason.indexOf(0) >= 0)
      throw DomainException.validation(List.of());
    var command = new Command(postingId, requestId, reason, targetClaimId);
    try {
      return execute(command, targetClaimId);
    } catch (TargetClosed lostTarget) {
      // The attempted move rolled back before publication. Reauthorize and reverse using the
      // same replay fingerprint. A competing source correction can still refuse the reversal.
      return execute(command, null);
    }
  }

  private Correction execute(Command command, UUID proposedTarget) {
    try {
      return Objects.requireNonNull(transaction.execute(status -> apply(command, proposedTarget)));
    } catch (InvalidDataAccessApiUsageException | IllegalArgumentException failure) {
      Throwable cause =
          failure instanceof InvalidDataAccessApiUsageException ? failure.getCause() : failure;
      if (cause instanceof IllegalArgumentException invalid
          && "IDEMPOTENCY_CONFLICT".equals(invalid.getMessage()))
        throw DomainException.conflict("IDEMPOTENCY_CONFLICT", "Request ID already used.");
      throw failure;
    }
  }

  private Correction apply(Command command, UUID proposedTarget) {
    UUID actor = actors.requireMutation(Operation.FINANCE_PAYMENT_CORRECT);
    var source =
        findAction
            .apply(command.postingId())
            .orElseThrow(() ->
                DomainException.notFound("PAYMENT_RESOURCE_NOT_FOUND", "Resource not found."));
    var sourceLocation =
        locateClaim.apply(source.claimId()).orElseThrow(ManagePostingCorrectionHandler::conflict);
    var target =
        Optional.ofNullable(proposedTarget)
            .flatMap(locateClaim)
            .filter(location -> !location.invoiceId().equals(source.invoiceId()));
    var ownerIds = new ArrayList<>(List.of(sourceLocation.studentId()));
    target.ifPresent(location -> ownerIds.add(location.studentId()));
    var owners = students.readAllLocked(ownerIds);
    target =
        target.filter(location ->
            owners.get(location.studentId()).subject() == StudentEligibility.Subject.STUDENT);
    var now = clock.instant().truncatedTo(ChronoUnit.MICROS);
    var request =
        new FinanceRequest(
            actor,
            "F16_CORRECT_POSTING",
            "dormitory",
            command.requestId(),
            ManageReceiptHandler.digest(writer.writeValueAsBytes(command)),
            now);
    var replay = requests.claim(request);
    if (replay.isPresent()) return reader.readValue(replay.get());

    var destination = target.orElse(null);
    var kind =
        destination == null
            ? ReceiptPostingCommand.Action.REVERSE
            : ReceiptPostingCommand.Action.MOVE;
    UUID actionId = UUID.randomUUID();
    var postingCommand =
        new ReceiptPostingCommand(
            actionId,
            source.receiptId(),
            kind,
            Optional.of(source.invoiceId()),
            target.map(location -> location.invoiceId()),
            source.amount(),
            source.id().toString(),
            Optional.of(source.id()),
            new TrustedActor(actor, now));
    var pending = new AtomicReference<Claim>();
    var posted =
        posting.apply(
            postingCommand,
            (receiptId, revision) -> {
              if (!source.receiptId().equals(receiptId)
                  || !source.id().toString().equals(revision)
                  || !lockActive.test(source)) throw conflict();
              if (destination != null) {
                pending.set(
                    lockClaim
                        .apply(proposedTarget, destination.studentId())
                        .filter(claim ->
                            claim.status() == Status.PENDING
                                && claim.invoiceId().equals(destination.invoiceId()))
                        .orElseThrow(TargetClosed::new));
              }
            });

    UUID exceptionId = destination == null ? UUID.randomUUID() : null;
    if (destination != null)
      confirmClaim.apply(Objects.requireNonNull(pending.get()), actor, posted.postedAt());
    appendCorrection.apply(
        source,
        new Action(
            actionId,
            source.receiptId(),
            destination == null ? source.claimId() : proposedTarget,
            destination == null ? source.invoiceId() : destination.invoiceId(),
            source.amount(),
            actor,
            posted.ledgerRevision(),
            posted.postedAt()),
        command.reason(),
        exceptionId);
    var result =
        new Correction(
            command.postingId(),
            posted.postingIds().getFirst(),
            destination == null ? null : posted.postingIds().get(1),
            exceptionId,
            source.receiptId(),
            posted.postedAt());
    requests.complete(request, writer.writeValueAsString(result));
    return result;
  }

  private static DomainException conflict() {
    return DomainException.conflict("RECEIPT_POSTING_CONFLICT", "The posting cannot be corrected.");
  }

  private static final class TargetClosed extends RuntimeException {}
}
