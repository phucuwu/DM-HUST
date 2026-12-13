package vn.edu.hust.dmhust.modules.finance.domain;

import java.time.LocalDate;
import java.util.*;

/** Immutable Finance invoice/student-month identity, not an authorization grant or balance. */
// TRACE: US-S2-F15-007 AC-S2-F15-007-02
public record InvoiceIdentity(UUID invoiceId, UUID studentAccountId, LocalDate billingMonth) {
  public InvoiceIdentity {
    Objects.requireNonNull(invoiceId);
    Objects.requireNonNull(studentAccountId);
    Objects.requireNonNull(billingMonth);
    if (billingMonth.getDayOfMonth() != 1)
      throw new IllegalArgumentException("Invalid invoice service month");
  }
}
