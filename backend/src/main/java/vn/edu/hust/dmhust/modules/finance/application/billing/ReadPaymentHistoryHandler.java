package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.math.BigInteger;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.application.port.read.InvoiceSnapshotReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PaymentHistoryReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PaymentHistoryReadRepository.Adjustment;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PaymentHistoryReadRepository.Posting;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceRow;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Claim;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/** Reads issued invoice summaries for the student identified by the active session. */
public final class ReadPaymentHistoryHandler {
  private static final BigInteger AMOUNT_LIMIT = BigInteger.TEN.pow(28);

  public enum Settlement {
    UNPAID,
    PARTIALLY_PAID,
    PAID,
    SETTLED_BY_ADJUSTMENT
  }

  public record Summary(
      UUID id,
      String invoiceReference,
      Instant issuedAt,
      LocalDate dueDate,
      Settlement settlement,
      String originalVnd,
      String adjustedVnd,
      String netConfirmedVnd,
      String outstandingVnd,
      String creditVnd,
      boolean overdue) {}

  public record Page(List<Summary> items, long total, int page, int size) {
    public Page {
      items = List.copyOf(items);
    }
  }

  public record Line(UUID id, String label, String amountVnd) {}

  public record InvoiceDetail(
      Summary summary,
      List<Line> lines,
      List<Adjustment> adjustments,
      List<Posting> postings,
      List<Claim> claims) {
    public InvoiceDetail {
      lines = List.copyOf(lines);
      adjustments = List.copyOf(adjustments);
      postings = List.copyOf(postings);
      claims = List.copyOf(claims);
    }
  }

  public static final class BalanceUnavailableException extends RuntimeException {
    public BalanceUnavailableException() {
      super("Authoritative invoice balances are unavailable.");
    }

    private BalanceUnavailableException(RuntimeException cause) {
      super("Authoritative invoice balances are unavailable.", cause);
    }
  }

  private final TransactionTemplate detailTransaction;
  private final PaymentHistoryReadRepository history;
  private final Permissions permissions;
  private final IdentityQueries identity;
  private final StudentEligibility students;
  private final PostedBalanceQuery balances;
  private final InvoiceSnapshotReadRepository invoices;
  private final Clock clock;
  private final ZoneId businessZone;

  public ReadPaymentHistoryHandler(
      PlatformTransactionManager manager,
      PaymentHistoryReadRepository history,
      Permissions permissions,
      IdentityQueries identity,
      StudentEligibility students,
      PostedBalanceQuery balances,
      InvoiceSnapshotReadRepository invoices,
      Clock clock,
      ZoneId businessZone) {
    detailTransaction = new TransactionTemplate(manager);
    detailTransaction.setReadOnly(true);
    detailTransaction.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
    this.history = Objects.requireNonNull(history);
    this.permissions = Objects.requireNonNull(permissions);
    this.identity = Objects.requireNonNull(identity);
    this.students = Objects.requireNonNull(students);
    this.balances = Objects.requireNonNull(balances);
    this.invoices = Objects.requireNonNull(invoices);
    this.clock = Objects.requireNonNull(clock);
    this.businessZone = Objects.requireNonNull(businessZone);
  }

  // TRACE: US-S2-F16-001 AC-S2-F16-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-195 BR-S2-PAY-02
  // TRACE: US-S2-F16-003 AC-S2-F16-003-02 BR-S2-PAY-02
  // TRACE: US-S2-F16-006 AC-S2-F16-006-01 BR-S2-PAY-02
  public Page list(int page, int size, InvoiceSnapshotReadRepository.Sort sort) {
    UUID owner = requireOwner();

    if (page < 0 || size < 1 || size > 100 || sort == null)
      throw DomainException.validation(
          List.of(new ValidationError("invoice", "INVALID", "Invalid invoice query.")));

    try {
      var cut = balances.captureReadReference(clock.instant());
      var snapshot = invoices.read(cut, null, owner, null, page, size, sort);
      if (!snapshot.scopeComplete()
          || snapshot.page() != page
          || snapshot.size() != size
          || snapshot.total() < snapshot.items().size()
          || snapshot.items().size() > size) throw new BalanceUnavailableException();

      var today = LocalDate.ofInstant(cut.asOf(), businessZone);
      var seen = new HashSet<UUID>();
      var summaries = new ArrayList<Summary>(snapshot.items().size());
      for (var item : snapshot.items()) {
        var balance = item.balance();
        if (!balance.complete()
            || !owner.equals(balance.studentAccountId())
            || !cut.equals(balance.reference())
            || !seen.add(balance.invoiceId())
            || item.issuedAt().isAfter(cut.asOf())) throw new BalanceUnavailableException();
        summaries.add(summary(item, today));
      }
      return new Page(summaries, snapshot.total(), page, size);
    } catch (IllegalStateException
        | DataAccessResourceFailureException
        | QueryTimeoutException failure) {
      throw new BalanceUnavailableException(failure);
    }
  }

  // TRACE: US-S2-F16-001 AC-S2-F16-001-01 BR-AUTH-03 BR-AUTH-04 BR-AUTH-195 BR-S2-PAY-02
  // TRACE: US-S2-F16-001 AC-S2-F16-001-02 BR-AUTH-03 BR-AUTH-04 BR-AUTH-195 BR-S2-NOT-02
  public InvoiceDetail read(UUID invoiceId) {
    try {
      return Objects.requireNonNull(
          detailTransaction.execute(status -> detail(invoiceId, requireOwner())));
    } catch (IllegalStateException
        | DataAccessResourceFailureException
        | QueryTimeoutException failure) {
      throw new BalanceUnavailableException(failure);
    }
  }

  private InvoiceDetail detail(UUID invoiceId, UUID owner) {
    var cut = balances.captureReadReference(clock.instant());
    var snapshot =
        invoices.read(cut, invoiceId, owner, null, 0, 1, InvoiceSnapshotReadRepository.Sort.ID_ASC);
    if (!snapshot.scopeComplete() || snapshot.page() != 0 || snapshot.size() != 1)
      throw new BalanceUnavailableException();
    if (snapshot.total() == 0 && snapshot.items().isEmpty())
      throw DomainException.notFound("PAYMENT_RESOURCE_NOT_FOUND", "Resource not found.");
    if (snapshot.total() != 1 || snapshot.items().size() != 1)
      throw new BalanceUnavailableException();
    var item = snapshot.items().getFirst();
    var balance = item.balance();
    if (!balance.complete()
        || !invoiceId.equals(balance.invoiceId())
        || !owner.equals(balance.studentAccountId())
        || !cut.equals(balance.reference())
        || item.issuedAt().isAfter(cut.asOf())) throw new BalanceUnavailableException();

    var events = history.readOwn(invoiceId, owner, cut);
    var lineIds = new HashSet<UUID>();
    var original = BigInteger.ZERO;
    var lines = new ArrayList<Line>(item.lines().size());
    for (var line : item.lines()) {
      if (!lineIds.add(line.id()) || !line.serviceMonth().equals(balance.billingMonth()))
        throw new BalanceUnavailableException();
      original = original.add(line.roundedAmount());
      lines.add(new Line(line.id(), line.kind().name(), amount(line.roundedAmount())));
    }

    var netAdjustments =
        events.adjustments().stream()
            .map(Adjustment::deltaVnd)
            .reduce(BigInteger.ZERO, BigInteger::add);
    var netReceipts =
        events.postings().stream().map(Posting::deltaVnd).reduce(BigInteger.ZERO, BigInteger::add);
    if (!original.equals(balance.originalTotal())
        || !netAdjustments.equals(balance.netAdjustments())
        || !netReceipts.equals(balance.netReceipts())) throw new BalanceUnavailableException();
    return new InvoiceDetail(
        summary(item, LocalDate.ofInstant(cut.asOf(), businessZone)),
        lines,
        events.adjustments(),
        events.postings(),
        events.claims());
  }

  public List<PaymentHistoryReadRepository.InvoiceEffect> readActionInvoices(UUID actionId) {
    try {
      return Objects.requireNonNull(
          detailTransaction.execute(status -> {
            var effects = history.findOwnedEffects(actionId, requireOwner());
            if (effects.isEmpty())
              throw DomainException.notFound("PAYMENT_RESOURCE_NOT_FOUND", "Resource not found.");
            return effects;
          }));
    } catch (DataAccessResourceFailureException | QueryTimeoutException failure) {
      throw new BalanceUnavailableException(failure);
    }
  }

  /**
   * The invoice of the caller's own adjustment; another student's is not found, as a missing one.
   */
  // TRACE: US-S2-F17-002 AC-S2-F17-002-04 BR-AUTH-04
  public UUID readAdjustmentInvoice(UUID adjustmentId) {
    try {
      return Objects.requireNonNull(
          detailTransaction.execute(status ->
              history
                  .findOwnedAdjustmentInvoice(adjustmentId, requireOwner())
                  .orElseThrow(() ->
                      DomainException.notFound(
                          "PAYMENT_RESOURCE_NOT_FOUND", "Resource not found."))));
    } catch (DataAccessResourceFailureException | QueryTimeoutException failure) {
      throw new BalanceUnavailableException(failure);
    }
  }

  private UUID requireOwner() {
    permissions.require(Operation.STUDENT_PAYMENT_OWN_READ);
    var owner =
        identity
            .current()
            .orElseThrow(
                () -> DomainException.unauthenticated("UNAUTHENTICATED", "Sign in required."));
    var facts = students.read(owner.accountId());
    if (!owner.isStudent()
        || !owner.accountId().equals(facts.accountId())
        || facts.subject() != StudentEligibility.Subject.STUDENT
        || !facts.accountActive()
        || !facts.profileApproved())
      throw DomainException.forbidden("FORBIDDEN", "An active approved student is required.");
    return owner.accountId();
  }

  private static Summary summary(InvoiceSnapshotReadRepository.Invoice item, LocalDate today) {
    var balance = item.balance();
    return new Summary(
        balance.invoiceId(),
        balance.invoiceReference(),
        item.issuedAt(),
        balance.dueDate(),
        settlement(balance),
        amount(balance.originalTotal()),
        amount(balance.adjustedCharges()),
        amount(balance.netReceipts()),
        amount(balance.positiveOutstanding()),
        amount(balance.credit()),
        balance.positiveOutstanding().signum() > 0 && today.isAfter(balance.dueDate()));
  }

  private static Settlement settlement(BalanceRow balance) {
    if (balance.adjustedCharges().signum() == 0) return Settlement.SETTLED_BY_ADJUSTMENT;
    if (balance.positiveOutstanding().signum() == 0) return Settlement.PAID;
    if (balance.netReceipts().signum() == 0) return Settlement.UNPAID;
    return Settlement.PARTIALLY_PAID;
  }

  private static String amount(BigInteger amount) {
    if (amount.compareTo(AMOUNT_LIMIT) >= 0) throw new BalanceUnavailableException();
    return amount.toString();
  }
}
