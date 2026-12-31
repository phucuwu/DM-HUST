package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.time.*;
import java.util.*;
import java.util.function.Supplier;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.InvoiceSnapshotReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.domain.FinancialReadReference;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.*;

/** Finance-authorized invoice snapshots; never reconstructs an unavailable retained calculation. */
public final class ReadInvoiceHandler {
  public record Query(
      UUID invoiceId,
      UUID studentId,
      LocalDate month,
      int page,
      int size,
      InvoiceSnapshotReadRepository.Sort sort,
      UUID referenceId,
      Instant asOf) {}

  public record Line(
      vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord.Line original,
      InvoiceLineBasisDecoder.Available explanation) {}

  public record Invoice(InvoiceSnapshotReadRepository.Invoice original, List<Line> lines) {
    public Invoice {
      lines = List.copyOf(lines);
    }
  }

  public record Result(
      List<Invoice> items, long total, int page, int size, FinancialReadReference reference) {
    public Result {
      items = List.copyOf(items);
    }
  }

  private final FinanceActorGuard actors;
  private final InvoiceSnapshotReadRepository invoices;
  private final ReadFinancialReferenceHandler references;
  private final ManageFinancialReferenceHandler captures;
  private final InvoiceLineBasisDecoder decoder;

  public ReadInvoiceHandler(
      FinanceActorGuard actors,
      InvoiceSnapshotReadRepository invoices,
      ReadFinancialReferenceHandler references,
      ManageFinancialReferenceHandler captures,
      InvoiceLineBasisDecoder decoder) {
    this.actors = Objects.requireNonNull(actors);
    this.invoices = Objects.requireNonNull(invoices);
    this.references = Objects.requireNonNull(references);
    this.captures = Objects.requireNonNull(captures);
    this.decoder = Objects.requireNonNull(decoder);
  }

  // TRACE: US-S2-F15-001 AC-S2-F15-001-04
  // TRACE: US-S2-F15-001 AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-008 AC-S2-F15-008-03 AC-S2-F15-008-04
  public Result read(Supplier<Query> input) {
    actors.requireRead(Operation.FINANCE_INVOICE_READ);
    var q = Objects.requireNonNull(input.get());
    if (q.page() < 0
        || q.size() < 1
        || q.size() > 100
        || q.sort() == null
        || (q.month() != null && q.month().getDayOfMonth() != 1)
        || (q.referenceId() != null && q.asOf() != null))
      throw DomainException.validation(
          List.of(new ValidationError("invoice", "INVALID", "Invalid invoice query.")));
    var ref =
        q.referenceId() != null
            ? references.resolve(q::referenceId)
            : q.asOf() != null ? captures.captureForRead(q.asOf()) : captures.captureForRead();
    var cut = new BalanceReference(ref.asOf(), ref.ledgerRevision());
    var page = page(cut, q);
    if (page.page() != q.page()
        || page.size() != q.size()
        || page.total() < 0
        || page.items().size() > q.size()) throw new IllegalStateException("Mixed invoice page");
    var seen = new HashSet<UUID>();
    var result = new ArrayList<Invoice>();
    for (var item : page.items()) {
      var b = item.balance();
      if (!seen.add(b.invoiceId())
          || !cut.equals(b.reference())
          || (q.invoiceId() != null && !q.invoiceId().equals(b.invoiceId()))
          || (q.studentId() != null && !q.studentId().equals(b.studentAccountId()))
          || (q.month() != null && !q.month().equals(b.billingMonth()))
          || item.issuedAt().isAfter(cut.asOf()))
        throw new IllegalStateException("Mixed invoice projection");
      var lines = new ArrayList<Line>();
      var lineIds = new HashSet<UUID>();
      for (var line : item.lines()) {
        if (!lineIds.add(line.id()) || !line.serviceMonth().equals(b.billingMonth()))
          throw new IllegalStateException("Mixed invoice line identity");
        var decoded = decoder.decode(line);
        if (!(decoded instanceof InvoiceLineBasisDecoder.Available available))
          throw new IllegalStateException("Invoice retained explanation is unavailable");
        lines.add(new Line(line, available));
      }
      if (b.complete()
          && (lines.isEmpty()
              || !item.lines().stream()
                  .map(l -> l.roundedAmount())
                  .reduce(java.math.BigInteger.ZERO, java.math.BigInteger::add)
                  .equals(b.originalTotal())))
        throw new IllegalStateException("Unreconciled invoice lines");
      result.add(new Invoice(item, lines));
    }
    if (q.invoiceId() != null && result.isEmpty()) throw DomainException.notFound();
    return new Result(result, page.total(), page.page(), page.size(), ref);
  }

  /** The response reports completeness per invoice, so a dormitory-wide page needs only its own. */
  private InvoiceSnapshotReadRepository.Listing page(BalanceReference cut, Query q) {
    if (q.invoiceId() == null && q.studentId() == null)
      return invoices.list(cut, q.month(), q.page(), q.size(), q.sort());
    var scope =
        invoices.read(cut, q.invoiceId(), q.studentId(), q.month(), q.page(), q.size(), q.sort());
    return new InvoiceSnapshotReadRepository.Listing(
        scope.items(), scope.total(), scope.page(), scope.size());
  }
}
