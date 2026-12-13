package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.finance.domain.SourceCorrection;
import vn.edu.hust.dmhust.modules.finance.domain.UtilityTariff;

/**
 * Persists an initial revision after the command checks schedule eligibility and locks the basis.
 */
public interface TariffWriteRepository {
  void insert(UUID tariffId, UtilityTariff.Rate rate, UUID actorId, Instant recordedAt);

  /** Caller has validated the future transition and protected basis under existing guards. */
  void amend(
      UUID tariffId, UtilityTariff.Rate previous, UtilityTariff.Rate next, SourceCorrection origin);
}
