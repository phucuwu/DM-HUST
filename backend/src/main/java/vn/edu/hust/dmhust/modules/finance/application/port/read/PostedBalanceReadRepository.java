package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.time.*;
import java.util.Optional;
import vn.edu.hust.dmhust.modules.finance.contract.*;

/** One committed SQL snapshot per query; never a caller transaction, lock or reference write. */
public interface PostedBalanceReadRepository {
  BalanceReference capture(Instant asOf);

  BalancePage read(
      BalanceReference reference,
      BalanceFilter filter,
      Optional<InvoiceKey> after,
      int limit,
      Optional<LocalDate> dueDate);

  BalanceSlice readRows(
      BalanceReference reference,
      BalanceFilter filter,
      Optional<InvoiceKey> after,
      int limit,
      Optional<LocalDate> dueDate);
}
