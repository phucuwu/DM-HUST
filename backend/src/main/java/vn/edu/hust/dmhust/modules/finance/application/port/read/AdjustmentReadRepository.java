package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.util.*;
import vn.edu.hust.dmhust.modules.finance.domain.ChargeAdjustment;

/** Trusted Finance read after caller permission/row scope; never returns private evidence bytes. */
public interface AdjustmentReadRepository {
  Optional<ChargeAdjustment> find(UUID adjustmentId);

  Optional<ChargeAdjustment> origin(UUID invoiceId, UUID sourceCorrectionId);

  Optional<Page> history(UUID invoiceId, int page, int size);

  record Page(UUID invoiceId, List<ChargeAdjustment> adjustments, long total, int page, int size) {
    public Page {
      adjustments = List.copyOf(adjustments);
    }
  }
}
