package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import java.time.*;
import java.util.*;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord;

/**
 * Atomic owned persistence after fresh source/actor/student guards and all-ready batch admission.
 */
public interface BillingIssueWriteRepository {
  record ZeroResult(
      UUID resultId, UUID basisRevisionId, UUID studentAccountId, LocalDate billingMonth) {
    public ZeroResult {
      Objects.requireNonNull(resultId);
      Objects.requireNonNull(basisRevisionId);
      Objects.requireNonNull(studentAccountId);
      Objects.requireNonNull(billingMonth);
      if (billingMonth.getDayOfMonth() != 1)
        throw new IllegalArgumentException("Invalid no-charge month");
    }
  }

  PublicationWriteRepository.Published issue(
      List<BillingIssueRecord> positives, List<ZeroResult> zeros, UUID actor, Instant requestedAt);
}
