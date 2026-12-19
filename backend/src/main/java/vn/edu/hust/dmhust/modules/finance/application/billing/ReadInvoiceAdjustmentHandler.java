package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.util.*;
import java.util.function.Supplier;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.AdjustmentAtReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.domain.FinancialReadReference;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * A committed source cut and the same authoritative posted-balance SQL precede history delivery.
 */
public final class ReadInvoiceAdjustmentHandler {
  public record Query(
      UUID invoiceId, int page, int size, AdjustmentAtReadRepository.Sort sort, UUID referenceId) {}

  public record Result(AdjustmentAtReadRepository.Page page, FinancialReadReference reference) {}

  private final FinanceActorGuard actors;
  private final AdjustmentAtReadRepository adjustments;
  private final ReadFinancialReferenceHandler references;
  private final ManageFinancialReferenceHandler commands;

  public ReadInvoiceAdjustmentHandler(
      FinanceActorGuard actors,
      AdjustmentAtReadRepository adjustments,
      ReadFinancialReferenceHandler references,
      ManageFinancialReferenceHandler commands) {
    this.actors = Objects.requireNonNull(actors);
    this.adjustments = Objects.requireNonNull(adjustments);
    this.references = Objects.requireNonNull(references);
    this.commands = Objects.requireNonNull(commands);
  }

  // TRACE: US-S2-F15-001
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-007 AC-S2-F15-007-01
  // TRACE: US-S2-F15-008 AC-S2-F15-008-03
  public Result read(Supplier<Query> input) {
    actors.requireRead(Operation.FINANCE_INVOICE_READ);
    var q = Objects.requireNonNull(input.get());
    Objects.requireNonNull(q.invoiceId());
    Objects.requireNonNull(q.sort());
    if (q.page() < 0 || q.size() < 1 || q.size() > 100)
      throw new IllegalArgumentException("Invalid adjustment history page");
    var ref =
        q.referenceId() == null ? commands.captureForRead() : references.resolve(q::referenceId);
    var page =
        adjustments
            .history(
                q.invoiceId(),
                new BalanceReference(ref.asOf(), ref.ledgerRevision()),
                q.page(),
                q.size(),
                q.sort())
            .orElseThrow(DomainException::notFound);
    if (!q.invoiceId().equals(page.invoiceId())
        || page.page() != q.page()
        || page.size() != q.size())
      throw new IllegalStateException("Mixed adjustment history projection");
    return new Result(page, ref);
  }
}
