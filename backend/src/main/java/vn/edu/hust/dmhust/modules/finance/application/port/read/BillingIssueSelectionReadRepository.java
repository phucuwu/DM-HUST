package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.math.BigInteger;
import java.time.*;
import java.util.*;

/** Finance-owned current result identities. A missing row is never a zero charge. */
public interface BillingIssueSelectionReadRepository {
  enum State {
    MISSING,
    PREVIEW,
    ISSUED,
    NO_CHARGE
  }

  record Selection(
      UUID studentAccountId,
      LocalDate billingMonth,
      State state,
      UUID resultId,
      long revision,
      UUID basisRevisionId,
      UUID invoiceId,
      BigInteger originalTotal,
      LocalDate originalDueDate,
      Instant issuedAt) {
    public Selection {
      Objects.requireNonNull(studentAccountId);
      Objects.requireNonNull(billingMonth);
      Objects.requireNonNull(state);
      if (billingMonth.getDayOfMonth() != 1)
        throw new IllegalArgumentException("Invalid billing month");
      if (state == State.MISSING) {
        if (resultId != null
            || basisRevisionId != null
            || invoiceId != null
            || originalTotal != null
            || originalDueDate != null
            || issuedAt != null
            || revision != 0)
          throw new IllegalArgumentException("Missing result contains Finance facts");
      } else {
        Objects.requireNonNull(resultId);
        Objects.requireNonNull(basisRevisionId);
        if (revision < 1) throw new IllegalArgumentException("Invalid result revision");
        if (state == State.ISSUED || (state == State.PREVIEW && invoiceId != null)) {
          Objects.requireNonNull(invoiceId);
          Objects.requireNonNull(originalTotal);
          Objects.requireNonNull(originalDueDate);
          Objects.requireNonNull(issuedAt);
          if (originalTotal.signum() <= 0)
            throw new IllegalArgumentException("Issued invoice must be positive");
        } else if (invoiceId != null
            || originalTotal != null
            || originalDueDate != null
            || issuedAt != null) {
          throw new IllegalArgumentException("Result has incomplete original invoice facts");
        }
      }
    }
  }

  /** One item per requested student in unsigned UUID order; an absent result is explicit. */
  List<Selection> read(LocalDate billingMonth, Set<UUID> studentAccountIds);
}
