package vn.edu.hust.dmhust.modules.notification.application.debtreport;

import java.time.Instant;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.notification.domain.DebtReportStatus;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * What a Finance Staff member asks the debt report for (contracts/http-api.md §2). Every field may
 * be {@code null}: no reference means now; no student and no billing month mean every one; no
 * status means {@link DebtReportStatus#OUTSTANDING}. {@code status} holds the names as requested;
 * the handler checks them after the caller's permission.
 */
public record DebtReportQuery(
    Instant reference, UUID studentAccountId, YearMonth billingMonth, List<String> status) {

  public DebtReportQuery {
    status = status == null ? List.of() : List.copyOf(status);
  }

  /** The same query at a fixed reference. */
  public DebtReportQuery at(Instant fixedReference) {
    return new DebtReportQuery(fixedReference, studentAccountId, billingMonth, status);
  }

  /**
   * The requested statuses, {@code OUTSTANDING} when none.
   *
   * @throws DomainException 400 for a name that is not a status
   */
  // TRACE: US-S2-F17-006 AC-S2-F17-006-04
  public Set<DebtReportStatus> statuses() {
    if (status.isEmpty()) {
      return EnumSet.of(DebtReportStatus.OUTSTANDING);
    }
    Set<DebtReportStatus> result = EnumSet.noneOf(DebtReportStatus.class);
    List<ValidationError> errors = new ArrayList<>();
    for (String name : status) {
      try {
        result.add(DebtReportStatus.valueOf(name.strip()));
      } catch (IllegalArgumentException e) {
        errors.add(
            new ValidationError(
                "status", "INVALID", "Must be OUTSTANDING, SETTLED, CREDIT or ALL."));
      }
    }
    if (!errors.isEmpty()) {
      throw DomainException.validation(errors);
    }
    return result;
  }
}
