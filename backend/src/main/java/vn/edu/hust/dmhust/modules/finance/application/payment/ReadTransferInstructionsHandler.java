package vn.edu.hust.dmhust.modules.finance.application.payment;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadPaymentHistoryHandler.BalanceUnavailableException;
import vn.edu.hust.dmhust.modules.finance.application.port.read.InvoiceSnapshotReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ReceivingQrReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.platform.error.DomainException;

@Service
public final class ReadTransferInstructionsHandler {
  public enum State {
    AVAILABLE,
    TEXT_ONLY,
    DESTINATION_UNAVAILABLE,
    SETTLED
  }

  public record Fields(
      String bank,
      String beneficiary,
      String accountNumber,
      String invoiceReference,
      String suggestedVnd,
      String currency) {}

  public record Instructions(State state, Fields fields, String qrPngBase64) {}

  private final TransactionTemplate transaction;
  private final Permissions permissions;
  private final IdentityQueries identity;
  private final StudentEligibility students;
  private final PostedBalanceQuery balances;
  private final InvoiceSnapshotReadRepository invoices;
  private final ReceivingQrReadRepository destinations;
  private final Clock clock;

  public ReadTransferInstructionsHandler(
      PlatformTransactionManager manager,
      Permissions permissions,
      IdentityQueries identity,
      StudentEligibility students,
      PostedBalanceQuery balances,
      InvoiceSnapshotReadRepository invoices,
      ReceivingQrReadRepository destinations,
      Clock clock) {
    transaction = new TransactionTemplate(manager);
    transaction.setReadOnly(true);
    transaction.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
    this.permissions = permissions;
    this.identity = identity;
    this.students = students;
    this.balances = balances;
    this.invoices = invoices;
    this.destinations = destinations;
    this.clock = clock;
  }

  // TRACE: US-S2-F16-002 AC-S2-F16-002-02 AC-S2-F16-002-03 BR-S2-PAY-02
  public Instructions read(UUID invoiceId) {
    permissions.require(Operation.STUDENT_PAYMENT_OWN_READ);
    var actor =
        identity
            .current()
            .orElseThrow(
                () -> DomainException.unauthenticated("UNAUTHENTICATED", "Sign in required."));
    var facts = students.read(actor.accountId());
    if (!actor.isStudent()
        || !actor.accountId().equals(facts.accountId())
        || facts.subject() != StudentEligibility.Subject.STUDENT
        || !facts.accountActive()
        || !facts.profileApproved())
      throw DomainException.forbidden("FORBIDDEN", "An active approved student is required.");
    try {
      return Objects.requireNonNull(
          transaction.execute(status -> instructions(invoiceId, actor.accountId())));
    } catch (IllegalStateException
        | DataAccessResourceFailureException
        | QueryTimeoutException failure) {
      throw new BalanceUnavailableException();
    }
  }

  private Instructions instructions(UUID invoiceId, UUID owner) {
    var cut = balances.captureReadReference(clock.instant().truncatedTo(ChronoUnit.MICROS));
    var page =
        invoices.read(cut, invoiceId, owner, null, 0, 1, InvoiceSnapshotReadRepository.Sort.ID_ASC);
    if (!page.scopeComplete()) throw new BalanceUnavailableException();
    if (page.items().isEmpty() && page.total() == 0)
      throw DomainException.notFound("PAYMENT_RESOURCE_NOT_FOUND", "Resource not found.");
    if (page.items().size() != 1 || page.total() != 1) throw new BalanceUnavailableException();
    var invoice = page.items().getFirst();
    var balance = invoice.balance();
    if (!balance.complete()
        || !cut.equals(balance.reference())
        || !invoiceId.equals(balance.invoiceId())
        || !owner.equals(balance.studentAccountId())
        || invoice.issuedAt().isAfter(cut.asOf())) throw new BalanceUnavailableException();
    if (balance.positiveOutstanding().signum() == 0)
      return new Instructions(State.SETTLED, null, null);
    var effective = destinations.effectiveAt(cut.asOf());
    if (effective.isEmpty()) return new Instructions(State.DESTINATION_UNAVAILABLE, null, null);
    var account = effective.get();
    var fields =
        new Fields(
            account.bank(),
            account.beneficiary(),
            account.accountNumber(),
            balance.invoiceReference(),
            balance.positiveOutstanding().toString(),
            "VND");
    return new Instructions(
        account.qrPngBase64() == null ? State.TEXT_ONLY : State.AVAILABLE,
        fields,
        account.qrPngBase64());
  }
}
