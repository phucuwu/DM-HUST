package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.time.LocalDate;
import java.util.*;
import vn.edu.hust.dmhust.modules.finance.domain.InvoiceIdentity;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;

/** Issued targets only; unresolved/no-charge month results need separate admission. */
public interface UtilityCorrectionTargetReadRepository {
  /** A 251st issued target exists: the whole discovery is refused rather than truncated. */
  final class TargetLimitExceededException extends IllegalStateException {
    public TargetLimitExceededException() {
      super("Correction requires a larger reviewed atomic scope");
    }
  }

  /** Caller stabilizes source scope and rechecks the complete target set before publication. */
  List<InvoiceIdentity> issuedTargets(
      Set<UUID> roomIds, Meter.Utility utility, LocalDate fromMonth, LocalDate untilMonthExclusive);
}
