package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.math.BigInteger;
import java.util.Optional;
import java.util.UUID;

/**
 * Posted receipt actions as the Finance ledger and F16's immutable {@code
 * finance_payment_posting_action} rows record them (receipt-posting-handoff-v1 §2, record 31). Read
 * inside the posting caller's transaction after its invoice locks; it takes no lock and writes
 * nothing. The correction link of an action is read from its action row; the completed {@code
 * RECEIPT_POSTING_V1} replay row still carries it for replays.
 */
public interface ReceiptActionReadRepository {
  /** The replay namespace whose completed rows name each posted action. */
  String OPERATION = "RECEIPT_POSTING_V1";

  /** The replay response field holding the corrected action id of a REVERSE or MOVE. */
  String CORRECTS_FIELD = "correctsActionId";

  /** Whether a RECEIPT or REVERSAL ledger row already carries {@code actionId}. */
  boolean posted(UUID actionId);

  /**
   * The amount of {@code correctedActionId}'s RECEIPT on {@code invoiceId} that earlier corrections
   * of that action have not yet reversed or moved away; empty when {@code correctedActionId} is not
   * a posted action of {@code receiptId} with a RECEIPT on {@code invoiceId}.
   */
  Optional<BigInteger> stillEffective(UUID receiptId, UUID correctedActionId, UUID invoiceId);
}
