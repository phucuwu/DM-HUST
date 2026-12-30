package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.time.*;
import java.util.*;
import vn.edu.hust.dmhust.modules.finance.contract.*;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord;

/** Immutable original provenance and posted amounts at one retained publication cut. */
public interface InvoiceSnapshotReadRepository {
  enum Sort {
    ISSUED_ASC,
    ISSUED_DESC,
    ID_ASC,
    ID_DESC
  }

  record Invoice(
      BalanceRow balance,
      Instant issuedAt,
      UUID basisRevision,
      List<BillingIssueRecord.Line> lines) {
    public Invoice {
      lines = List.copyOf(lines);
    }
  }

  record Page(List<Invoice> items, long total, int page, int size, boolean scopeComplete) {
    public Page {
      items = List.copyOf(items);
    }
  }

  Page read(
      BalanceReference reference,
      UUID invoiceId,
      UUID studentId,
      LocalDate month,
      int page,
      int size,
      Sort sort);
}
