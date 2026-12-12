package vn.edu.hust.dmhust.modules.finance.domain;

import java.math.*;
import java.time.*;
import java.util.*;

/**
 * Exact already-prepared C source facts for one original issue; no client amount is authoritative.
 */
// TRACE: US-S2-F15-006 AC-S2-F15-006-02 AC-S2-F15-006-03 AC-S2-F15-006-04 AC-S2-F15-006-06
public record BillingIssueRecord(
    UUID invoiceId,
    UUID resultId,
    UUID basisRevisionId,
    UUID studentAccountId,
    LocalDate billingMonth,
    LocalDate dueDate,
    BigInteger originalTotal,
    List<Line> lines) {
  public enum Kind {
    RENT,
    ELECTRICITY,
    WATER
  }

  public record Line(
      UUID id,
      UUID roomId,
      UUID roomTypeId,
      LocalDate serviceMonth,
      Kind kind,
      int nights,
      int monthDays,
      BigDecimal quantity,
      String exactBasisJson,
      BigInteger roundedAmount,
      String roundingRuleVersion,
      String assignmentRevision,
      String basisRefsJson,
      String rentRevision,
      String readingRevision,
      String tariffRevision) {
    public Line {
      Objects.requireNonNull(id);
      Objects.requireNonNull(roomId);
      Objects.requireNonNull(roomTypeId);
      Objects.requireNonNull(serviceMonth);
      Objects.requireNonNull(kind);
      ExactMoney.quantity(quantity);
      ExactMoney.unsigned(roundedAmount);
      if (serviceMonth.getDayOfMonth() != 1
          || monthDays != YearMonth.from(serviceMonth).lengthOfMonth()
          || nights < 0
          || nights > monthDays
          || Objects.requireNonNull(exactBasisJson).isBlank()
          || Objects.requireNonNull(basisRefsJson).isBlank())
        throw new IllegalArgumentException("Invalid invoice line period or basis");
      text(roundingRuleVersion, 64);
      text(assignmentRevision, 128);
      if (kind == Kind.RENT) {
        text(rentRevision, 128);
        if (readingRevision != null || tariffRevision != null)
          throw new IllegalArgumentException("Rent line has utility provenance");
      } else {
        text(readingRevision, 128);
        text(tariffRevision, 128);
        if (rentRevision != null)
          throw new IllegalArgumentException("Utility line has rent provenance");
      }
    }
  }

  public BillingIssueRecord {
    Objects.requireNonNull(invoiceId);
    Objects.requireNonNull(resultId);
    Objects.requireNonNull(basisRevisionId);
    Objects.requireNonNull(studentAccountId);
    Objects.requireNonNull(billingMonth);
    Objects.requireNonNull(dueDate);
    ExactMoney.unsigned(originalTotal);
    lines = List.copyOf(lines);
    if (billingMonth.getDayOfMonth() != 1
        || originalTotal.signum() == 0
        || lines.isEmpty()
        || !lines.stream().allMatch(line -> line.serviceMonth().equals(billingMonth))
        || !lines.stream()
            .map(Line::roundedAmount)
            .reduce(BigInteger.ZERO, BigInteger::add)
            .equals(originalTotal)
        || lines.stream().map(Line::id).distinct().count() != lines.size())
      throw new IllegalArgumentException("Unreconciled original invoice");
  }

  private static void text(String value, int max) {
    if (Objects.requireNonNull(value).isBlank() || value.codePointCount(0, value.length()) > max)
      throw new IllegalArgumentException("Invalid invoice line provenance");
  }
}
