package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * A retained prepared batch (B-1) with the <b>current</b> result and current revision of each case
 * (B-5), read in one statement. Nothing is recomputed.
 */
public interface BillingBatchReadRepository {
  /** One case: what the preparer retained, then the result as it is now. */
  record Case(
      UUID studentAccountId,
      UUID resultId,
      UUID preparedRevisionId,
      String stateAtPrepare,
      String state,
      long revision,
      UUID currentRevisionId,
      String basisJson,
      String coverageJson,
      UUID invoiceId,
      BigInteger originalTotal,
      LocalDate originalDueDate,
      Instant issuedAt) {
    public Case {
      Objects.requireNonNull(studentAccountId);
      Objects.requireNonNull(resultId);
      Objects.requireNonNull(preparedRevisionId);
      Objects.requireNonNull(stateAtPrepare);
      Objects.requireNonNull(state);
      Objects.requireNonNull(currentRevisionId);
      Objects.requireNonNull(basisJson);
      Objects.requireNonNull(coverageJson);
    }
  }

  record Batch(
      UUID id,
      LocalDate billingMonth,
      String revision,
      UUID preparedBy,
      Instant preparedAt,
      int selectedCount,
      List<Case> cases) {
    public Batch {
      Objects.requireNonNull(id);
      Objects.requireNonNull(billingMonth);
      Objects.requireNonNull(revision);
      Objects.requireNonNull(preparedBy);
      Objects.requireNonNull(preparedAt);
      cases = List.copyOf(cases);
    }
  }

  /** Empty for an unknown id. A read-only snapshot: no lock, no write. */
  Optional<Batch> find(UUID batchId);
}
