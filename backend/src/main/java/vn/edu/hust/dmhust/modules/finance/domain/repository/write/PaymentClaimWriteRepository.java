package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/** Own-claim commands use an existing caller transaction and Finance's lock order. */
public interface PaymentClaimWriteRepository {
  enum Status {
    PENDING,
    WITHDRAWN,
    REJECTED,
    CONFIRMED
  }

  record Claim(
      UUID id,
      UUID invoiceId,
      UUID priorClaimId,
      LocalDate reportedDate,
      BigInteger reportedAmountVnd,
      String reportedReference,
      Instant submittedAt,
      Status status,
      Instant decisionAt,
      String permittedReason) {}

  record Submission(
      UUID invoiceId,
      UUID priorClaimId,
      LocalDate reportedDate,
      BigInteger reportedAmountVnd,
      String reportedReference) {}

  record ReviewClaim(Claim claim, UUID ownerId) {}

  record Evidence(String contentType, byte[] content) {
    public Evidence {
      content = content.clone();
    }

    @Override
    public byte[] content() {
      return content.clone();
    }
  }

  record ClaimLocation(UUID studentId, UUID invoiceId) {}

  Optional<ClaimLocation> locateClaim(UUID claimId);

  boolean ownsInvoice(UUID invoiceId, UUID ownerId);

  boolean ownsClaim(UUID claimId, UUID ownerId);

  boolean lockOwnedInvoice(UUID invoiceId, UUID ownerId);

  Optional<Claim> lockOwnedClaim(UUID claimId, UUID ownerId);

  /** The caller has independently authorized active Finance Staff. */
  Optional<ReviewClaim> lockClaimForReview(UUID claimId);

  /** Caller holds the owned invoice lock, including when the submission is new. */
  Optional<Claim> findExactSubmission(Submission submission, Evidence evidence);

  Claim insert(UUID id, Submission submission, Evidence evidence, Instant submittedAt);

  /** Caller holds the claim lock and has rechecked the current state. */
  Claim withdraw(Claim pending, UUID ownerId, Instant decisionAt);

  Claim confirm(Claim pending, UUID actor, Instant decisionAt);

  /** Caller holds the same claim lock used by student withdrawal. */
  Claim reject(Claim pending, UUID financeActor, Instant decisionAt, String reason);

  Optional<Evidence> findOwnedEvidence(UUID claimId, UUID ownerId);
}
