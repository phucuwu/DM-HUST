package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.util.*;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.domain.ChargeAdjustment;

/** Same canonical posted-balance basis and immutable cut, then scoped adjustment pagination. */
public interface AdjustmentAtReadRepository {
  enum Sort {
    POSTED_ASC,
    POSTED_DESC,
    ID_ASC
  }

  record Page(UUID invoiceId, List<ChargeAdjustment> adjustments, long total, int page, int size) {
    public Page {
      adjustments = List.copyOf(adjustments);
    }
  }

  Optional<Page> history(UUID invoiceId, BalanceReference reference, int page, int size, Sort sort);
}
