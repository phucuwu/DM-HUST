package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import java.math.BigInteger;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The minimal F16 receipt and posting-action rows F15 needs (record 31): the early FK-parent locks,
 * the receipt-tier lock taken through {@code ReceiptLock}, and the immutable action row. Every
 * method joins the caller's read-write transaction.
 */
public interface PaymentActionWriteRepository {

  /**
   * The receipt as locked at its tier, with the revision derived from its recorded actions. The
   * receipt row is immutable; its revision is the count of its posting actions, written under this
   * same row lock, so a stale caller sees another count.
   */
  record LockedReceipt(
      UUID receiptId,
      UUID studentAccountId,
      BigInteger amountVnd,
      long actionCount,
      BigInteger confirmedNetVnd) {
    public LockedReceipt {
      Objects.requireNonNull(receiptId);
      Objects.requireNonNull(studentAccountId);
      Objects.requireNonNull(amountVnd);
      Objects.requireNonNull(confirmedNetVnd);
      if (actionCount < 0) throw new IllegalArgumentException("Invalid receipt action count");
    }

    /** The receipt revision F16 callers echo as {@code expectedReceiptRevision}. */
    public String revision() {
      return Long.toString(actionCount);
    }
  }

  /** One committed posting action, recorded after {@code ReceiptPosting.apply} published it. */
  record PostedAction(
      UUID actionId,
      UUID receiptId,
      Kind kind,
      Optional<UUID> sourceInvoiceId,
      Optional<UUID> targetInvoiceId,
      BigInteger amountVnd,
      Optional<UUID> correctsActionId,
      String expectedReceiptRevision,
      UUID actorAccountId,
      long ledgerRevision,
      Instant postedAt) {
    /** The action kinds of receipt-posting-handoff-v1 §2. */
    public enum Kind {
      CONFIRM,
      REVERSE,
      MOVE
    }

    public PostedAction {
      Objects.requireNonNull(actionId);
      Objects.requireNonNull(receiptId);
      Objects.requireNonNull(kind);
      Objects.requireNonNull(sourceInvoiceId);
      Objects.requireNonNull(targetInvoiceId);
      Objects.requireNonNull(amountVnd);
      Objects.requireNonNull(correctsActionId);
      Objects.requireNonNull(expectedReceiptRevision);
      Objects.requireNonNull(actorAccountId);
      Objects.requireNonNull(postedAt);
      if (amountVnd.signum() <= 0 || ledgerRevision < 1)
        throw new IllegalArgumentException("Invalid posted payment action");
    }
  }

  /**
   * Tier {@code user_account} then {@code student} (FC-2): the actor row and every student FK
   * parent the action can touch, {@code FOR KEY SHARE} in ascending key order, before any Finance
   * tier.
   */
  void lockParents(UUID actorAccountId, Set<UUID> studentAccountIds);

  /** Receipt tier, after the guard and invoice tiers: the receipt row {@code FOR UPDATE}. */
  Optional<LockedReceipt> lockReceipt(UUID receiptId);

  /** Inserts the immutable action row; the caller still holds the receipt lock. */
  void record(PostedAction action);
}
