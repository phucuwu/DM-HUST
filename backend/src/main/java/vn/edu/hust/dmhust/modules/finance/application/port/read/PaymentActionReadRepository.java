package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.util.Optional;
import java.util.UUID;

/**
 * Unlocked discovery over the minimal F16 receipt and action rows (record 31), read before the
 * caller takes its FK-parent locks. Every answer is rechecked under the receipt lock.
 */
public interface PaymentActionReadRepository {
  /** The student a receipt belongs to; empty for an unknown receipt. */
  Optional<UUID> receiptStudent(UUID receiptId);

  /** The receipt an already recorded action belongs to; empty when no action row exists. */
  Optional<UUID> receiptOfAction(UUID actionId);
}
