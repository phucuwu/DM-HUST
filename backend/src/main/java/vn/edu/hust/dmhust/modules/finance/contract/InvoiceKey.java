package vn.edu.hust.dmhust.modules.finance.contract;

import java.time.LocalDate;
import java.util.*;

/** Ascending month/account/invoice key, in PostgreSQL UUID byte order. */
public record InvoiceKey(LocalDate billingMonth, UUID studentAccountId, UUID invoiceId)
    implements Comparable<InvoiceKey> {
  public InvoiceKey {
    Objects.requireNonNull(billingMonth);
    Objects.requireNonNull(studentAccountId);
    Objects.requireNonNull(invoiceId);
    if (billingMonth.getDayOfMonth() != 1)
      throw new IllegalArgumentException("Invalid billing month key");
  }

  @Override
  public int compareTo(InvoiceKey other) {
    int result = billingMonth.compareTo(other.billingMonth);
    if (result == 0) result = uuid(studentAccountId, other.studentAccountId);
    return result == 0 ? uuid(invoiceId, other.invoiceId) : result;
  }

  private static int uuid(UUID a, UUID b) {
    int first = Long.compareUnsigned(a.getMostSignificantBits(), b.getMostSignificantBits());
    return first == 0
        ? Long.compareUnsigned(a.getLeastSignificantBits(), b.getLeastSignificantBits())
        : first;
  }
}
