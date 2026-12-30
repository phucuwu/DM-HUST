package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.BillingBatchReadRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * GET of a retained prepared batch. Any active Finance actor may read any batch (B-3); the
 * permission is checked before the path is parsed. Unknown id is 404.
 */
public final class ReadBillingBatchHandler {
  private final FinanceActorGuard actors;
  private final BillingBatchReadRepository batches;
  private final BillingBatchProjection projection;

  public ReadBillingBatchHandler(
      FinanceActorGuard actors,
      BillingBatchReadRepository batches,
      BillingBatchProjection projection) {
    this.actors = Objects.requireNonNull(actors);
    this.batches = Objects.requireNonNull(batches);
    this.projection = Objects.requireNonNull(projection);
  }

  // TRACE: US-S2-F15-001 AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-006 AC-S2-F15-006-02 AC-S2-F15-006-04
  public BillingBatchResult read(Supplier<UUID> input) {
    actors.requireRead(Operation.FINANCE_BILLING_READ);
    var id = Objects.requireNonNull(input.get());
    return projection.project(batches.find(id).orElseThrow(DomainException::notFound));
  }
}
