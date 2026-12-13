package vn.edu.hust.dmhust.modules.finance.domain;

import java.math.BigInteger;
import java.time.*;
import java.util.*;

/** Pure issuance admission over actual guarded prepared facts; performs no financial write. */
public final class BillingIssuePolicy {
  private final BillingCalendarPolicy calendar;

  public BillingIssuePolicy(Clock clock, ZoneId zone) {
    calendar = new BillingCalendarPolicy(clock, zone);
  }

  public sealed interface Selected permits Pending, Completed {
    YearMonth month();

    UUID studentId();

    UUID resultId();
  }

  public record Pending(
      YearMonth month,
      UUID studentId,
      UUID resultId,
      BigInteger total,
      List<BigInteger> roundedLines,
      boolean complete,
      boolean fresh)
      implements Selected {
    public Pending {
      Objects.requireNonNull(month);
      Objects.requireNonNull(studentId);
      Objects.requireNonNull(resultId);
      ExactMoney.unsigned(total);
      roundedLines = List.copyOf(roundedLines);
      roundedLines.forEach(ExactMoney::unsigned);
    }
  }

  public record Completed(
      YearMonth month,
      UUID studentId,
      UUID resultId,
      Optional<UUID> invoiceId,
      BigInteger originalTotal)
      implements Selected {
    public Completed {
      Objects.requireNonNull(month);
      Objects.requireNonNull(studentId);
      Objects.requireNonNull(resultId);
      Objects.requireNonNull(invoiceId);
      ExactMoney.unsigned(originalTotal);
      if (invoiceId.isPresent() != (originalTotal.signum() > 0))
        throw new IllegalArgumentException("Completed charge/invoice identity is inconsistent");
    }
  }

  public enum Action {
    PRESERVE,
    ISSUE,
    NO_CHARGE
  }

  public record Decision(Selected selected, Action action) {
    public Decision {
      Objects.requireNonNull(selected);
      Objects.requireNonNull(action);
      if ((selected instanceof Completed) != (action == Action.PRESERVE)
          || (selected instanceof Pending p
              && (p.total().signum() == 0) != (action == Action.NO_CHARGE)))
        throw new IllegalArgumentException("Inconsistent issuance decision");
    }
  }

  public record Plan(boolean ready, String reason, List<Decision> decisions) {
    public Plan {
      decisions = List.copyOf(decisions);
      if (ready != (reason == null) || (!ready && !decisions.isEmpty()))
        throw new IllegalArgumentException("Inconsistent issuance plan");
    }
  }

  /** Caller supplies actual current results and freshly recomputed previews under all guards. */
  // TRACE: US-S2-F15-006 AC-S2-F15-006-01 AC-S2-F15-006-02 AC-S2-F15-006-04
  // TRACE: US-S2-F15-006 AC-S2-F15-006-03 BR-RT-03 BR-RM-55
  public Plan prepare(
      YearMonth month,
      LocalDate due,
      String expectedRevision,
      String actualRevision,
      List<Selected> selected) {
    Objects.requireNonNull(month);
    Objects.requireNonNull(due);
    revision(expectedRevision);
    revision(actualRevision);
    var cases = List.copyOf(selected);
    if (cases.isEmpty() || cases.size() > 250)
      throw new IllegalArgumentException("Selected batch count outside1..250");
    var students = new HashSet<UUID>();
    var results = new HashSet<UUID>();
    for (var item : cases) {
      if (!students.add(item.studentId()) || !results.add(item.resultId()))
        throw new IllegalArgumentException("Repeated student or result in selected month");
      if (!month.equals(item.month())) return failure("SOURCE_IDENTITY_MISMATCH");
    }
    if (!expectedRevision.equals(actualRevision)) return failure("STALE_BATCH");
    boolean pending = false;
    for (var item : cases) {
      if (!(item instanceof Pending preview)) continue;
      pending = true;
      if (!preview.complete()) return failure("BATCH_NOT_READY");
      if (!preview.fresh()) return failure("STALE_PREVIEW");
      var sum = preview.roundedLines().stream().reduce(BigInteger.ZERO, BigInteger::add);
      if (!sum.equals(preview.total())) return failure("UNRECONCILED_CHARGE");
    }
    // Finding an already completed output is recovery, not a new issuance or a due-date change.
    if (pending) calendar.validateIssue(month, due);
    var decisions =
        cases.stream()
            .sorted(Comparator.comparing(Selected::studentId, UtilitySharePolicy.STUDENT_ORDER))
            .map(item ->
                new Decision(
                    item,
                    item instanceof Completed
                        ? Action.PRESERVE
                        : ((Pending) item).total().signum() == 0 ? Action.NO_CHARGE : Action.ISSUE))
            .toList();
    return new Plan(true, null, decisions);
  }

  private void revision(String value) {
    if (value.isBlank() || value.codePointCount(0, value.length()) > 128)
      throw new IllegalArgumentException("Invalid batch revision");
  }

  private Plan failure(String reason) {
    return new Plan(false, reason, List.of());
  }
}
