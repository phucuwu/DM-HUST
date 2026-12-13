package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import java.time.Instant;
import java.util.*;
import vn.edu.hust.dmhust.modules.finance.domain.MeterReadingPolicy;
import vn.edu.hust.dmhust.modules.finance.domain.SourceCorrection;

/**
 * Canonical persistence after assignment, chronology and evidence authorization checks by the
 * command.
 */
public interface ReadingWriteRepository {
  record AcceptedReading(
      MeterReadingPolicy.Reading reading,
      UUID evidenceId,
      UUID actorId,
      Instant acceptedAt,
      UUID importId) {
    public AcceptedReading(
        MeterReadingPolicy.Reading reading, UUID evidenceId, UUID actorId, Instant acceptedAt) {
      this(reading, evidenceId, actorId, acceptedAt, null);
    }

    public AcceptedReading {
      Objects.requireNonNull(reading);
      Objects.requireNonNull(evidenceId);
      Objects.requireNonNull(actorId);
      Objects.requireNonNull(acceptedAt);
      if (reading.observedAt().getNano() % 1000 != 0 || acceptedAt.isBefore(reading.observedAt()))
        throw new IllegalArgumentException("Invalid reading or acceptance time");
    }
  }

  /** Caller owns one transaction and earlier guards. Returns canonical IDs in input order. */
  List<UUID> insertAll(List<AcceptedReading> readings);

  /** Caller validates actual evidence/temporal neighbors and owns meter/billing/source guards. */
  void correct(
      UUID readingId,
      long expectedRevision,
      MeterReadingPolicy.Reading replacement,
      SourceCorrection origin);
}
