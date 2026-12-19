package vn.edu.hust.dmhust.modules.finance.application.meter;

import java.util.*;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.MeterAssignmentReadRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

/** Immutable first revision for creation replay, even after the current assignment is replaced. */
public final class ReadOriginalMeterAssignmentHandler {
  private final FinanceActorGuard actors;
  private final MeterAssignmentReadRepository assignments;

  public ReadOriginalMeterAssignmentHandler(
      FinanceActorGuard actors, MeterAssignmentReadRepository assignments) {
    this.actors = actors;
    this.assignments = assignments;
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01 AC-S2-F15-002-08
  public UUID revision(UUID assignmentId) {
    actors.requireRead(Operation.FINANCE_METER_READ);
    var page =
        assignments
            .history(Objects.requireNonNull(assignmentId), 0, 1)
            .orElseThrow(() -> new IllegalStateException("Missing original assignment history"));
    if (!page.assignmentId().equals(assignmentId)
        || page.revisions().size() != 1
        || page.revisions().getFirst().revision() != 1)
      throw new IllegalStateException("Invalid original assignment history");
    return page.revisions().getFirst().id();
  }
}
