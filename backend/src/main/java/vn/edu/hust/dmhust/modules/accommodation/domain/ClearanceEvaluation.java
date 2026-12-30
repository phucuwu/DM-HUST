package vn.edu.hust.dmhust.modules.accommodation.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * One evaluation of a clearance against Finance's answer.
 *
 * @param referenceAt the time the finance result was read for
 * @param ledgerRevision Finance's ledger revision at that time
 * @param studentRevision the student's own finance revision there
 * @param blocks what still blocks, without repetition; empty when nothing does
 */
public record ClearanceEvaluation(
    Instant evaluatedAt,
    Instant referenceAt,
    long ledgerRevision,
    long studentRevision,
    List<ClearanceBlock> blocks) {

  public ClearanceEvaluation {
    Objects.requireNonNull(evaluatedAt, "evaluatedAt");
    Objects.requireNonNull(referenceAt, "referenceAt");
    blocks = List.copyOf(blocks.stream().distinct().sorted().toList());
  }

  public boolean ready() {
    return blocks.isEmpty();
  }
}
