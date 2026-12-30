package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceRequest;

/**
 * B-1 prepared batches (record 31): written once by the preparer, in its transaction, then never
 * changed. Not a financial record (B-6); each case points to the result revision it was prepared
 * from.
 */
public interface BillingBatchWriteRepository {
  /** One selected student-month and the result revision the preparer left current. */
  record Case(
      UUID studentAccountId,
      UUID resultId,
      long resultRevision,
      UUID resultRevisionId,
      String stateAtPrepare,
      boolean preservedCompleted) {
    public Case {
      Objects.requireNonNull(studentAccountId);
      Objects.requireNonNull(resultId);
      Objects.requireNonNull(resultRevisionId);
      if (resultRevision < 1
          || !List.of("PREVIEW", "NO_CHARGE", "ISSUED").contains(stateAtPrepare)
          || preservedCompleted == "PREVIEW".equals(stateAtPrepare))
        throw new IllegalArgumentException("Invalid prepared batch case");
    }
  }

  record Batch(
      UUID id,
      LocalDate billingMonth,
      String revision,
      UUID preparedBy,
      Instant preparedAt,
      FinanceRequest request,
      List<Case> cases) {
    public Batch {
      Objects.requireNonNull(id);
      Objects.requireNonNull(billingMonth);
      Objects.requireNonNull(preparedBy);
      Objects.requireNonNull(preparedAt);
      Objects.requireNonNull(request);
      cases = List.copyOf(cases);
      if (billingMonth.getDayOfMonth() != 1
          || Objects.requireNonNull(revision).isBlank()
          || revision.codePointCount(0, revision.length()) > 128
          || cases.isEmpty()
          || cases.size() > 250
          || !preparedBy.equals(request.actor())
          || cases.stream().map(Case::studentAccountId).distinct().count() != cases.size()
          || cases.stream().map(Case::resultId).distinct().count() != cases.size())
        throw new IllegalArgumentException("Invalid prepared batch");
    }
  }

  /** Inserts the batch and every case in the caller's read-write transaction. */
  void save(Batch batch);
}
