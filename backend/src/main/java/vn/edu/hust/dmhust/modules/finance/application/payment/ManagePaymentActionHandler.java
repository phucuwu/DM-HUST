package vn.edu.hust.dmhust.modules.finance.application.payment;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.application.port.read.InvoiceReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PaymentActionReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.PostingResult;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPosting;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPostingCommand;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPostingCommand.Action;
import vn.edu.hust.dmhust.modules.finance.domain.InvoiceIdentity;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentActionWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentActionWriteRepository.PostedAction;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * The minimal F16 caller of {@link ReceiptPosting} (record 31): records one immutable posting
 * action of a canonical receipt and its ledger effect in ONE transaction. No HTTP route; F16's
 * claim and staff workflow, and its authorization, stay with C-F16, which passes the trusted actor
 * in the command.
 *
 * <p>Lock order (constitution §V, FC-2, receipt-posting-handoff-v1 §3): unlocked discovery of the
 * receipt's student and the invoice owners → {@code user_account} (actor) → {@code student} FK
 * parents → inside {@code apply}: replay row → billing guard → invoices → this handler's {@link
 * vn.edu.hust.dmhust.modules.finance.contract.ReceiptLock} on the receipt row with its revision
 * recheck → publication fence; the action row is inserted last, under every lock it references. A
 * replay returns the original result without locking the receipt or writing a second row.
 */
public final class ManagePaymentActionHandler {
  /** Refusal of a stale {@code expectedReceiptRevision}. */
  public static final String STALE_REVISION = "RECEIPT_REVISION_CONFLICT";

  public static final String CONFLICT = "RECEIPT_POSTING_CONFLICT";

  private final TransactionTemplate transaction;
  private final PaymentActionReadRepository reads;
  private final InvoiceReadRepository invoices;
  private final PaymentActionWriteRepository writes;
  private final ReceiptPosting posting;

  public ManagePaymentActionHandler(
      PlatformTransactionManager manager,
      PaymentActionReadRepository reads,
      InvoiceReadRepository invoices,
      PaymentActionWriteRepository writes,
      ReceiptPosting posting) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    this.reads = Objects.requireNonNull(reads);
    this.invoices = Objects.requireNonNull(invoices);
    this.writes = Objects.requireNonNull(writes);
    this.posting = Objects.requireNonNull(posting);
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-01 BR-S2-PAY-02
  public PostingResult post(ReceiptPostingCommand command) {
    Objects.requireNonNull(command);
    return Objects.requireNonNull(
        transaction.execute(status -> {
          var receiptStudent =
              reads
                  .receiptStudent(command.receiptId())
                  .orElseThrow(() -> DomainException.conflict(CONFLICT, "Unknown receipt"));
          Set<UUID> students = new HashSet<>();
          students.add(receiptStudent);
          for (UUID invoice : invoiceIds(command))
            // An unknown invoice adds no parent; ReceiptPosting refuses it before any effect.
            invoices
                .identify(invoice)
                .map(InvoiceIdentity::studentAccountId)
                .ifPresent(students::add);
          writes.lockParents(command.actor().accountId(), students);

          var locked = new AtomicBoolean();
          var result =
              posting.apply(
                  command,
                  (receiptId, expectedRevision) -> {
                    if (!locked.compareAndSet(false, true))
                      throw new IllegalStateException("The receipt lock is taken once");
                    recheck(command, receiptId, expectedRevision);
                  });
          if (locked.get()) {
            writes.record(posted(command, result));
          } else if (!reads
              .receiptOfAction(command.actionId())
              .filter(command.receiptId()::equals)
              .isPresent()) {
            throw new IllegalStateException("A replayed posting has no recorded payment action");
          }
          return result;
        }));
  }

  private void recheck(ReceiptPostingCommand command, UUID receiptId, String expectedRevision) {
    if (!command.receiptId().equals(receiptId))
      throw new IllegalStateException("The receipt lock was asked for another receipt");
    var receipt =
        writes
            .lockReceipt(receiptId)
            .orElseThrow(() -> DomainException.conflict(CONFLICT, "Unknown receipt"));
    if (!receipt.revision().equals(expectedRevision))
      throw DomainException.conflict(STALE_REVISION, "The receipt changed since it was read");
    if (command.action() == Action.CONFIRM
        && receipt.confirmedNetVnd().add(command.amountVnd()).compareTo(receipt.amountVnd()) > 0)
      throw DomainException.conflict(CONFLICT, "The confirmation exceeds the receipt amount");
  }

  private static PostedAction posted(ReceiptPostingCommand c, PostingResult result) {
    return new PostedAction(
        c.actionId(),
        c.receiptId(),
        PostedAction.Kind.valueOf(c.action().name()),
        c.sourceInvoiceId(),
        c.targetInvoiceId(),
        c.amountVnd(),
        c.correctsActionId(),
        c.expectedReceiptRevision(),
        c.actor().accountId(),
        result.ledgerRevision(),
        result.postedAt());
  }

  private static ArrayList<UUID> invoiceIds(ReceiptPostingCommand command) {
    var ids = new ArrayList<UUID>(2);
    command.sourceInvoiceId().ifPresent(ids::add);
    command.targetInvoiceId().ifPresent(ids::add);
    return ids;
  }
}
