package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.util.*;
import vn.edu.hust.dmhust.modules.finance.domain.InvoiceIdentity;

/** Trusted discovery before collecting earlier parent guards; caller authorizes every use. */
public interface InvoiceReadRepository {
  Optional<InvoiceIdentity> identify(UUID invoiceId);

  /**
   * The ledger revision of the invoice's latest posting and the current publication head, read in
   * the caller's transaction. Empty for an unknown invoice.
   */
  record LedgerPosition(long invoiceRevision, long headRevision) {
    public LedgerPosition {
      if (invoiceRevision < 1 || headRevision < invoiceRevision)
        throw new IllegalArgumentException("Inconsistent invoice ledger position");
    }
  }

  Optional<LedgerPosition> ledgerPosition(UUID invoiceId);
}
