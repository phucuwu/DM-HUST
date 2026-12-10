package vn.edu.hust.dmhust.modules.finance.contract;

import java.time.LocalDate;
import java.util.*;

/** Trusted caller scope. Present-empty student IDs means no students, never all students. */
public record BalanceFilter(
    Optional<Set<UUID>> studentIds,
    Optional<LocalDate> billingMonthFrom,
    Optional<LocalDate> billingMonthTo,
    Status status) {
  public enum Status {
    OUTSTANDING,
    SETTLED,
    CREDIT,
    ALL
  }

  public BalanceFilter {
    studentIds = Objects.requireNonNull(studentIds).map(Set::copyOf);
    Objects.requireNonNull(billingMonthFrom);
    Objects.requireNonNull(billingMonthTo);
    Objects.requireNonNull(status);
    if (studentIds.isPresent() && studentIds.get().size() > 1000)
      throw new IllegalArgumentException("Student scope exceeds snapshot bound");
    for (var month : List.of(billingMonthFrom, billingMonthTo))
      if (month.isPresent() && month.get().getDayOfMonth() != 1)
        throw new IllegalArgumentException("Invalid billing month filter");
    if (billingMonthFrom.isPresent()
        && billingMonthTo.isPresent()
        && billingMonthFrom.get().isAfter(billingMonthTo.get()))
      throw new IllegalArgumentException("Reversed month filter");
  }

  public static BalanceFilter all() {
    return new BalanceFilter(Optional.empty(), Optional.empty(), Optional.empty(), Status.ALL);
  }

  public static BalanceFilter outstanding() {
    return new BalanceFilter(
        Optional.empty(), Optional.empty(), Optional.empty(), Status.OUTSTANDING);
  }
}
