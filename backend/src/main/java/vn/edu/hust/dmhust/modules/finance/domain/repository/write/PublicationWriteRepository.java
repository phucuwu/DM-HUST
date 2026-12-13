package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import java.math.BigInteger;
import java.time.Instant;
import java.util.*;

public interface PublicationWriteRepository {
  enum Stream {
    NOTICE,
    READINESS,
    INTERNAL
  }

  enum Kind {
    ORIGINAL,
    ADJUSTMENT,
    RECEIPT,
    REVERSAL,
    NO_CHARGE_RESULT,
    RESULT_STATE_CHANGED
  }

  /** Source IDs and actors must already have been verified by the owning authorized command. */
  record Posting(
      UUID id, UUID invoiceId, Kind kind, BigInteger signedAmount, UUID sourceId, UUID actorId) {
    public Posting {
      Objects.requireNonNull(id);
      Objects.requireNonNull(kind);
      Objects.requireNonNull(sourceId);
      Objects.requireNonNull(actorId);
      if (signedAmount.abs().compareTo(BigInteger.TEN.pow(28)) >= 0)
        throw new IllegalArgumentException("Posting exceeds money bound");
      if (kind == Kind.NO_CHARGE_RESULT || kind == Kind.RESULT_STATE_CHANGED) {
        if (signedAmount.signum() != 0 || invoiceId != null)
          throw new IllegalArgumentException(
              "Internal result event requires zero amount and no invoice");
      } else {
        Objects.requireNonNull(invoiceId);
        if (signedAmount.signum() == 0
            || ((kind == Kind.ORIGINAL || kind == Kind.REVERSAL) && signedAmount.signum() < 0)
            || (kind == Kind.RECEIPT && signedAmount.signum() > 0))
          throw new IllegalArgumentException("Posting sign does not match its effect on debt");
      }
    }
  }

  /** Metadata-only durable signal. Private source content belongs in the source history. */
  record Outcome(
      UUID eventId,
      UUID sourceId,
      String sourceRevision,
      UUID owner,
      UUID recipient,
      String audience,
      String type,
      Stream stream,
      UUID correctsEventId,
      String recordType,
      String recordRef) {
    public Outcome {
      Objects.requireNonNull(eventId);
      Objects.requireNonNull(sourceId);
      Objects.requireNonNull(owner);
      Objects.requireNonNull(stream);
      text(sourceRevision, 128);
      text(audience, 16);
      text(type, 48);
      text(recordType, 64);
      text(recordRef, 128);
    }

    private static void text(String value, int limit) {
      if (value.isBlank() || value.codePointCount(0, value.length()) > limit)
        throw new IllegalArgumentException("Invalid outcome metadata");
    }
  }

  record Published(long revision, Instant postedAt, long noticePosition, long readinessPosition) {}

  /** MANDATORY transaction, after all source/invoice/receipt and FK parent guards, fence last. */
  Published publish(List<Posting> postings, List<Outcome> outcomes, Instant requestedAt);
}
