package vn.edu.hust.dmhust.modules.finance.contract;

import java.math.BigInteger;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * One F16 posting action (receipt-posting-handoff-v1 §2). {@code actionId} is F16's immutable
 * posting-action id and the idempotency key; every ledger row of the action carries it as {@code
 * source_id}. The shape rules of integration-v1 hold: CONFIRM names only a target, REVERSE a source
 * and the corrected action, MOVE distinct source and target and the corrected action.
 */
public record ReceiptPostingCommand(
    UUID actionId,
    UUID receiptId,
    Action action,
    Optional<UUID> sourceInvoiceId,
    Optional<UUID> targetInvoiceId,
    BigInteger amountVnd,
    String expectedReceiptRevision,
    Optional<UUID> correctsActionId,
    TrustedActor actor) {

  /** The money bound shared with the ledger ({@code numeric(28,0)}). */
  public static final BigInteger MONEY_LIMIT = BigInteger.TEN.pow(28);

  public enum Action {
    CONFIRM,
    REVERSE,
    MOVE
  }

  /**
   * The actor F16 resolved, with the time of its fresh authorization check in the current attempt.
   * {@code checkedAt} changes on every attempt and is never part of the replay fingerprint.
   */
  public record TrustedActor(UUID accountId, Instant checkedAt) {
    public TrustedActor {
      Objects.requireNonNull(accountId);
      Objects.requireNonNull(checkedAt);
    }
  }

  public ReceiptPostingCommand {
    Objects.requireNonNull(actionId);
    Objects.requireNonNull(receiptId);
    Objects.requireNonNull(action);
    Objects.requireNonNull(sourceInvoiceId);
    Objects.requireNonNull(targetInvoiceId);
    Objects.requireNonNull(amountVnd);
    Objects.requireNonNull(correctsActionId);
    Objects.requireNonNull(actor);
    if (amountVnd.signum() <= 0 || amountVnd.compareTo(MONEY_LIMIT) >= 0)
      throw new IllegalArgumentException("Receipt amount must be positive whole VND below 10^28");
    if (expectedReceiptRevision == null
        || expectedReceiptRevision.isBlank()
        || expectedReceiptRevision.codePointCount(0, expectedReceiptRevision.length()) > 128)
      throw new IllegalArgumentException("Invalid expected receipt revision");
    boolean shaped =
        switch (action) {
          case CONFIRM ->
              targetInvoiceId.isPresent()
                  && sourceInvoiceId.isEmpty()
                  && correctsActionId.isEmpty();
          case REVERSE ->
              sourceInvoiceId.isPresent()
                  && correctsActionId.isPresent()
                  && targetInvoiceId.isEmpty();
          case MOVE ->
              sourceInvoiceId.isPresent()
                  && targetInvoiceId.isPresent()
                  && correctsActionId.isPresent()
                  && !sourceInvoiceId.equals(targetInvoiceId);
        };
    if (!shaped) throw new IllegalArgumentException("Invalid receipt posting action shape");
    if (correctsActionId.filter(actionId::equals).isPresent())
      throw new IllegalArgumentException("An action cannot correct itself");
  }
}
