package vn.edu.hust.dmhust.modules.finance.application.payment;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Function;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.audit.FinanceAudit;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceRequest;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Claim;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Evidence;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Status;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Submission;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.RequestWriteRepository;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.error.DomainException;

@Service
public final class ManagePaymentClaimHandler {
  private final TransactionTemplate transaction;
  private final IdentityQueries identity;
  private final Permissions permissions;
  private final StudentEligibility students;
  private final BiFunction<UUID, UUID, Boolean> ownsInvoice;
  private final BiFunction<UUID, UUID, Boolean> ownsClaim;
  private final BiFunction<UUID, UUID, Boolean> lockInvoice;
  private final BiFunction<UUID, UUID, Optional<Claim>> lockClaim;
  private final BiFunction<Submission, Evidence, Optional<Claim>> findExact;
  private final InsertClaim insertClaim;
  private final WithdrawClaim withdrawClaim;
  private final BiFunction<UUID, UUID, Optional<Evidence>> readEvidence;

  private interface InsertClaim {
    Claim apply(UUID id, Submission submission, Evidence evidence, Instant submittedAt);
  }

  private interface WithdrawClaim {
    Claim apply(Claim pending, UUID owner, Instant decidedAt);
  }

  private final RequestWriteRepository requests;
  private final AuditRecorder audit;
  private final Clock clock;
  private final Function<Object, byte[]> canonicalJson;
  private final Function<Claim, String> encodeClaim;
  private final Function<String, Claim> decodeClaim;
  private final PaymentClaimEvidenceValidator validator;

  public ManagePaymentClaimHandler(
      PlatformTransactionManager transactionManager,
      IdentityQueries identity,
      Permissions permissions,
      StudentEligibility students,
      PaymentClaimWriteRepository claims,
      RequestWriteRepository requests,
      AuditRecorder audit,
      Clock clock,
      ObjectMapper json) {
    this.transaction = new TransactionTemplate(transactionManager);
    this.transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    this.identity = identity;
    this.permissions = permissions;
    this.students = students;
    ownsInvoice = claims::ownsInvoice;
    ownsClaim = claims::ownsClaim;
    lockInvoice = claims::lockOwnedInvoice;
    lockClaim = claims::lockOwnedClaim;
    findExact = claims::findExactSubmission;
    insertClaim = claims::insert;
    withdrawClaim = claims::withdraw;
    readEvidence = claims::findOwnedEvidence;
    this.requests = requests;
    this.audit = audit;
    this.clock = clock;
    canonicalJson = json::writeValueAsBytes;
    encodeClaim = json::writeValueAsString;
    decodeClaim = body -> json.readValue(body, Claim.class);
    this.validator = new PaymentClaimEvidenceValidator();
  }

  // TRACE: US-S2-F16-003 AC-S2-F16-003-01 AC-S2-F16-003-02 BR-S2-PAY-02
  // TRACE: US-S2-F16-003 AC-S2-F16-003-06 BR-S2-PAY-01 BR-S2-PAY-02
  // TRACE: US-S2-F16-003 AC-S2-F16-003-04 BR-S2-PAY-01 BR-S2-PAY-02
  public Claim submit(UUID requestId, Submission submission, Evidence evidence) {
    UUID actor = owner(Operation.STUDENT_PAYMENT_OWN_CLAIM, false);
    if (!ownsInvoice.apply(submission.invoiceId(), actor)) throw hidden();
    validator.validate(evidence.contentType(), evidence.content());
    return Objects.requireNonNull(
        transaction.execute(ignored -> {
          UUID owner = owner(Operation.STUDENT_PAYMENT_OWN_CLAIM, true);
          if (!ownsInvoice.apply(submission.invoiceId(), owner)) throw hidden();
          var request =
              request(
                  owner,
                  "F16_SUBMIT_CLAIM",
                  requestId,
                  List.of(submission, evidence.contentType(), digest(evidence.content())));
          var replay = replay(request);
          if (replay != null) return replay;
          if (!lockInvoice.apply(submission.invoiceId(), owner)) throw hidden();
          if (submission.priorClaimId() != null) {
            var prior =
                lockClaim
                    .apply(submission.priorClaimId(), owner)
                    .filter(claim -> claim.invoiceId().equals(submission.invoiceId()))
                    .orElseThrow(ManagePaymentClaimHandler::hidden);
            if (prior.status() != Status.WITHDRAWN && prior.status() != Status.REJECTED)
              throw DomainException.conflict(
                  "PAYMENT_CLAIM_STATE_CONFLICT", "The earlier claim is not eligible.");
          }
          var existing = findExact.apply(submission, evidence);
          Claim result;
          if (existing.isPresent()) {
            result = existing.get();
          } else {
            result =
                insertClaim.apply(UUID.randomUUID(), submission, evidence, request.createdAt());
            record(owner, "PAYMENT_CLAIM_SUBMITTED", result, Map.of());
          }
          requests.complete(request, encodeClaim.apply(result));
          return result;
        }));
  }

  // TRACE: US-S2-F16-003 AC-S2-F16-003-05 BR-S2-PAY-02 BR-AUTH-03 BR-AUTH-04
  // TRACE: US-S2-F16-003 AC-S2-F16-003-03 BR-S2-PAY-02 BR-AUTH-03 BR-AUTH-04
  public Claim withdraw(UUID requestId, UUID claimId) {
    return Objects.requireNonNull(
        transaction.execute(ignored -> {
          UUID owner = owner(Operation.STUDENT_PAYMENT_OWN_CLAIM, true);
          if (!ownsClaim.apply(claimId, owner)) throw hidden();
          var request = request(owner, "F16_WITHDRAW_CLAIM", requestId, claimId);
          var replay = replay(request);
          if (replay != null) return replay;
          var pending =
              lockClaim.apply(claimId, owner).orElseThrow(ManagePaymentClaimHandler::hidden);
          if (pending.status() != Status.PENDING)
            throw DomainException.conflict(
                "PAYMENT_CLAIM_STATE_CONFLICT", "The claim is not Pending.");
          var withdrawn = withdrawClaim.apply(pending, owner, request.createdAt());
          record(owner, "PAYMENT_CLAIM_WITHDRAWN", withdrawn, Map.of("status", "PENDING"));
          requests.complete(request, encodeClaim.apply(withdrawn));
          return withdrawn;
        }));
  }

  // TRACE: US-S2-F16-001 AC-S2-F16-001-04 BR-AUTH-03 BR-AUTH-04 BR-AUTH-195 BR-S2-NOT-02
  public Evidence evidence(UUID claimId) {
    UUID owner = owner(Operation.STUDENT_PAYMENT_OWN_READ, false);
    return readEvidence.apply(claimId, owner).orElseThrow(ManagePaymentClaimHandler::hidden);
  }

  private UUID owner(Operation operation, boolean locked) {
    permissions.require(operation);
    var actor =
        identity
            .current()
            .orElseThrow(
                () -> DomainException.unauthenticated("UNAUTHENTICATED", "Sign in required."));
    var facts = locked ? students.readLocked(actor.accountId()) : students.read(actor.accountId());
    if (!actor.isStudent()
        || facts.subject() != StudentEligibility.Subject.STUDENT
        || !facts.accountActive()
        || !facts.profileApproved())
      throw DomainException.forbidden("FORBIDDEN", "An active approved student is required.");
    return actor.accountId();
  }

  private FinanceRequest request(UUID actor, String operation, UUID id, Object payload) {
    return new FinanceRequest(
        actor,
        operation,
        "F16",
        Objects.requireNonNull(id),
        digest(canonicalJson.apply(payload)),
        clock.instant().truncatedTo(ChronoUnit.MICROS));
  }

  private Claim replay(FinanceRequest request) {
    try {
      return requests.claim(request).map(decodeClaim).orElse(null);
    } catch (InvalidDataAccessApiUsageException | IllegalArgumentException failure) {
      var cause =
          failure instanceof InvalidDataAccessApiUsageException ? failure.getCause() : failure;
      if (cause instanceof IllegalArgumentException invalid
          && "IDEMPOTENCY_CONFLICT".equals(invalid.getMessage()))
        throw DomainException.conflict("IDEMPOTENCY_CONFLICT", "Request ID already used.");
      throw failure;
    }
  }

  private void record(UUID actor, String action, Claim claim, Map<String, Object> before) {
    audit.record(
        AuditEntry.byUser(
                actor,
                action,
                "PAYMENT_CLAIM",
                claim.id().toString(),
                before,
                Map.of("status", claim.status().name()))
            .withContext(FinanceAudit.STUDENT_CONTEXT));
  }

  private static DomainException hidden() {
    return DomainException.notFound("PAYMENT_RESOURCE_NOT_FOUND", "Resource not found.");
  }

  private static String digest(byte[] payload) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(payload));
    } catch (NoSuchAlgorithmException failure) {
      throw new IllegalStateException("SHA-256 unavailable", failure);
    }
  }
}
