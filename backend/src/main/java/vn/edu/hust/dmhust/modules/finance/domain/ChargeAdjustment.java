package vn.edu.hust.dmhust.modules.finance.domain;

import java.math.BigInteger;
import java.time.*;
import java.util.*;

/** Immutable adjustment metadata for a verified corrected source and matching publication. */
// TRACE: US-S2-F15-007 AC-S2-F15-007-01
public record ChargeAdjustment(
    UUID id,
    UUID invoiceId,
    BigInteger amount,
    String reason,
    UUID actorId,
    Instant postedAt,
    LocalDate serviceMonth,
    UUID sourceCorrectionId,
    long ledgerRevision) {
  public ChargeAdjustment {
    Objects.requireNonNull(id);
    Objects.requireNonNull(invoiceId);
    Objects.requireNonNull(actorId);
    Objects.requireNonNull(postedAt);
    Objects.requireNonNull(serviceMonth);
    Objects.requireNonNull(sourceCorrectionId);
    ExactMoney.unsigned(amount.abs());
    if (amount.signum() == 0
        || reason.isBlank()
        || reason.codePointCount(0, reason.length()) > 1000
        || serviceMonth.getDayOfMonth() != 1
        || postedAt.getNano() % 1000 != 0
        || ledgerRevision < 1)
      throw new IllegalArgumentException("Invalid charge adjustment metadata");
  }

  // TRACE: US-S2-F15-007 AC-S2-F15-007-01
  public void validateCharges(BigInteger previousCharges) {
    ExactMoney.unsigned(previousCharges);
    ExactMoney.unsigned(previousCharges.add(amount));
  }
}
