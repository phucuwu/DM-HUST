package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord;

/**
 * The read model of a prepared batch (§3 of billing-batch-read-prerequisites.md, B-4 and B-5): the
 * retained batch with each case's current result. {@code total} is null when a case is incomplete.
 */
public record BillingBatchResult(
    UUID id,
    LocalDate billingMonth,
    String revision,
    Instant preparedAt,
    boolean stale,
    boolean ready,
    List<Case> cases) {
  public BillingBatchResult {
    Objects.requireNonNull(id);
    Objects.requireNonNull(billingMonth);
    Objects.requireNonNull(revision);
    Objects.requireNonNull(preparedAt);
    cases = List.copyOf(cases);
  }

  /** A retained line with its decoded v1 explanation. */
  public record Line(
      BillingIssueRecord.Line original, InvoiceLineBasisDecoder.Available explanation) {
    public Line {
      Objects.requireNonNull(original);
      Objects.requireNonNull(explanation);
    }
  }

  public record Case(
      UUID studentAccountId,
      UUID resultId,
      String state,
      UUID currentRevisionId,
      boolean complete,
      List<Line> lines,
      BigInteger total,
      List<String> reasons) {
    public Case {
      Objects.requireNonNull(studentAccountId);
      Objects.requireNonNull(resultId);
      Objects.requireNonNull(state);
      Objects.requireNonNull(currentRevisionId);
      lines = List.copyOf(lines);
      reasons = List.copyOf(reasons);
      if (complete == (total == null) || complete != reasons.isEmpty())
        throw new IllegalArgumentException("Batch case completeness contradicts its total");
    }
  }
}
