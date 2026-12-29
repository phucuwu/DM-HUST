package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

/** Finance-owned readiness sources of one student, read lock-free in one SQL statement. */
public interface FinancialReadinessReadRepository {
  /**
   * Fails when the publication fence is missing and when {@code referenceRevision} lies beyond the
   * committed head.
   */
  FinancialReadinessSourceRow read(
      UUID studentAccountId, Set<LocalDate> requiredMonths, long referenceRevision);
}
