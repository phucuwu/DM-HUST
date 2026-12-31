package vn.edu.hust.dmhust.modules.finance.application.payment;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectReader;
import tools.jackson.databind.ObjectWriter;
import vn.edu.hust.dmhust.modules.finance.application.audit.FinanceAudit;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceRequest;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Claim;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.ReviewClaim;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Status;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Outcome;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Stream;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.RequestWriteRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.error.DomainException;

@Service
public final class ManagePaymentClaimRejectionHandler {
  private final TransactionTemplate transaction;
  private final FinanceActorGuard actors;
  private final Consumer<UUID> lockOwner;
  private final Function<UUID, Optional<ReviewClaim>> lockClaim;
  private final RejectClaim decide;
  private final PublicationWriteRepository publication;
  private final RequestWriteRepository requests;
  private final AuditRecorder audit;
  private final Clock clock;
  private final ObjectReader reader;
  private final ObjectWriter writer;

  private interface RejectClaim {
    Claim apply(Claim pending, UUID actor, java.time.Instant at, String reason);
  }

  public ManagePaymentClaimRejectionHandler(
      PlatformTransactionManager manager,
      FinanceActorGuard actors,
      StudentEligibility students,
      PaymentClaimWriteRepository claims,
      PublicationWriteRepository publication,
      RequestWriteRepository requests,
      AuditRecorder audit,
      Clock clock,
      ObjectMapper json) {
    transaction = new TransactionTemplate(manager);
    transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    this.actors = actors;
    lockOwner =
        claimId ->
            claims
                .locateClaim(claimId)
                .ifPresent(location -> students.readLocked(location.studentId()));
    lockClaim = claims::lockClaimForReview;
    decide = claims::reject;
    this.publication = publication;
    this.requests = requests;
    this.audit = audit;
    this.clock = clock;
    reader = json.readerFor(Claim.class);
    writer = json.writer();
  }

  // TRACE: US-S2-F16-004 AC-S2-F16-004-06 BR-S2-PAY-02 BR-AUTH-03 BR-AUTH-04
  // TRACE: US-S2-F16-004 AC-S2-F16-004-06 BR-S2-NOT-02
  // TRACE: US-S2-F16-006 AC-S2-F16-006-02 BR-S2-NOT-02
  public Claim reject(UUID requestId, UUID claimId, String reason) {
    try {
      return Objects.requireNonNull(
          transaction.execute(status -> {
            UUID actor = actors.requireMutation(Operation.FINANCE_PAYMENT_REVIEW);
            if (requestId == null || reason == null || reason.isBlank() || reason.indexOf(0) >= 0)
              throw DomainException.validation(List.of());
            // The rejection notice references the student's account, so that account is locked
            // here,
            // in its place in the lock order, and not by the insert under the publication fence.
            lockOwner.accept(claimId);
            var at = clock.instant().truncatedTo(ChronoUnit.MICROS);
            var request =
                new FinanceRequest(
                    actor,
                    "F16_REJECT_CLAIM",
                    "dormitory",
                    requestId,
                    digest(writer.writeValueAsBytes(List.of(claimId, reason))),
                    at);
            var replay = requests.claim(request);
            if (replay.isPresent()) return reader.readValue(replay.get());
            var target =
                lockClaim
                    .apply(claimId)
                    .orElseThrow(() ->
                        DomainException.notFound(
                            "PAYMENT_RESOURCE_NOT_FOUND", "Resource not found."));
            if (target.claim().status() != Status.PENDING)
              throw DomainException.conflict(
                  "PAYMENT_CLAIM_STATE_CONFLICT", "The claim is not Pending.");
            var decidedAt =
                at.isBefore(target.claim().submittedAt()) ? target.claim().submittedAt() : at;
            var saved = decide.apply(target.claim(), actor, decidedAt, reason);
            audit.record(
                AuditEntry.byUser(
                        actor,
                        "PAYMENT_CLAIM_REJECTED",
                        "PAYMENT_CLAIM",
                        claimId.toString(),
                        Map.of("status", "PENDING"),
                        Map.of("status", "REJECTED"))
                    .withReason(reason)
                    .withContext(FinanceAudit.STAFF_CONTEXT));
            publication.publish(
                List.of(),
                List.of(
                    new Outcome(
                        UUID.randomUUID(),
                        claimId,
                        "REJECTED_V1",
                        target.ownerId(),
                        target.ownerId(),
                        "STUDENT",
                        "PAYMENT_CLAIM_REJECTED",
                        Stream.NOTICE,
                        null,
                        "PAYMENT_CLAIM",
                        claimId.toString())),
                decidedAt);
            requests.complete(request, writer.writeValueAsString(saved));
            return saved;
          }));
    } catch (InvalidDataAccessApiUsageException | IllegalArgumentException failure) {
      var cause =
          failure instanceof InvalidDataAccessApiUsageException ? failure.getCause() : failure;
      if (cause instanceof IllegalArgumentException invalid
          && "IDEMPOTENCY_CONFLICT".equals(invalid.getMessage()))
        throw DomainException.conflict(
            "IDEMPOTENCY_CONFLICT", "Request identity was used with different values.");
      throw failure;
    }
  }

  private static String digest(byte[] input) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input));
    } catch (NoSuchAlgorithmException failure) {
      throw new IllegalStateException("SHA-256 unavailable", failure);
    }
  }
}
