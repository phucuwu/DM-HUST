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
import vn.edu.hust.dmhust.modules.finance.application.port.read.InvoiceSnapshotReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceRow;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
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

  public static final class BalanceUnavailableException extends RuntimeException {
    public BalanceUnavailableException() {
      super("Authoritative invoice balances are unavailable.");
    }

    private BalanceUnavailableException(RuntimeException cause) {
      super("Authoritative invoice balances are unavailable.", cause);
    }
  }

  private final Permissions permissions;
  private final IdentityQueries identity;
  private final StudentEligibility students;
  private final PostedBalanceQuery balances;
  private final InvoiceSnapshotReadRepository invoices;
  private final Clock clock;
  private final ZoneId businessZone;

  public ReadPaymentHistoryHandler(
      Permissions permissions,
      IdentityQueries identity,
      StudentEligibility students,
      PostedBalanceQuery balances,
      InvoiceSnapshotReadRepository invoices,
      Clock clock,
      ZoneId businessZone) {
    this.permissions = Objects.requireNonNull(permissions);
    this.identity = Objects.requireNonNull(identity);
    this.students = Objects.requireNonNull(students);
    this.balances = Objects.requireNonNull(balances);
    this.invoices = Objects.requireNonNull(invoices);
    this.clock = Objects.requireNonNull(clock);
    this.businessZone = Objects.requireNonNull(businessZone);
  }

  // TRACE: US-S2-F16-001 AC-S2-F16-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-195 BR-S2-PAY-02
  public Page list(int page, int size, InvoiceSnapshotReadRepository.Sort sort) {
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

    if (page < 0 || size < 1 || size > 100 || sort == null)
      throw DomainException.validation(
          List.of(new ValidationError("invoice", "INVALID", "Invalid invoice query.")));

    try {
      var cut = balances.captureReadReference(clock.instant());
      var snapshot = invoices.read(cut, null, owner.accountId(), null, page, size, sort);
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
            || !owner.accountId().equals(balance.studentAccountId())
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
