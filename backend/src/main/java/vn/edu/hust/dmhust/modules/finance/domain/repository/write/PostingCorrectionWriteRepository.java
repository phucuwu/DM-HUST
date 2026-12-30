package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceiptVerificationWriteRepository.Action;

/**
 * F16 owns the retained bank identity and active action under the caller's F15 posting transaction.
 */
public interface PostingCorrectionWriteRepository {
  /**
   * Resolve a confirmation action or a MOVE's receipt leg, including superseded history for replay.
   */
  Optional<Action> findAction(UUID postingId);

  /** Called from the F15 lock callback after locking both invoice owners and invoices. */
  boolean lockActive(Action source);

  /**
   * A MOVE targets a different invoice. A REVERSE keeps the source and opens the supplied
   * exception.
   */
  void appendCorrection(Action source, Action correction, String reason, UUID exceptionId);
}
