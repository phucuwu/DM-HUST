package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/** The caller owns authorization, Finance request reservation and write-transaction boundaries. */
public interface ReceiptVerificationWriteRepository {
  /** The receipt revision a confirmation holds: the receipt has no active posting. */
  String UNPOSTED_REVISION = "UNPOSTED_V1";

  record Proof(
      UUID accountId,
      String canonicalBankId,
      LocalDate receivedDate,
      Instant receivedAt,
      String currency,
      BigDecimal amount,
      byte[] pdf) {
    public Proof {
      pdf = pdf.clone();
    }

    @Override
    public byte[] pdf() {
      return pdf.clone();
    }
  }

  record Receipt(UUID id, Proof proof) {}

  record Observation(
      UUID id,
      Instant openedAt,
      String kind,
      UUID receiptId,
      String reason,
      UUID claimId,
      Proof proof) {}

  record Action(
      UUID id,
      UUID receiptId,
      UUID claimId,
      UUID invoiceId,
      BigInteger amount,
      UUID actor,
      long ledgerRevision,
      Instant postedAt) {}

  /** Lock the dormitory timeline before matching the recorded destination. */
  boolean matchesEffectiveDestination(Proof proof);

  boolean receivingAccountExists(UUID accountId);

  Optional<Observation> findOpenObservation(UUID id);

  /** Recheck the resolution after taking the observation lock. */
  Optional<Observation> lockOpenObservation(UUID id);

  Optional<Receipt> findReceipt(UUID id);

  /** Lock the immutable canonical receipt before checking its current active posting. */
  boolean lockReceipt(UUID id);

  boolean hasActivePosting(UUID receiptId);

  Observation open(
      UUID id,
      String kind,
      String reason,
      UUID claimId,
      UUID receiptId,
      Proof proof,
      UUID actor,
      Instant at);

  /** Return empty on an already-retained account and bank code pair. */
  Optional<Receipt> insertReceipt(UUID id, Proof proof, UUID actor, Instant at);

  void resolve(UUID observationId, UUID receiptId, UUID actor, Instant at);

  /** Bind the F15 posting result to the claim, receipt and single active effect. */
  void appendConfirmation(Action action);
}
