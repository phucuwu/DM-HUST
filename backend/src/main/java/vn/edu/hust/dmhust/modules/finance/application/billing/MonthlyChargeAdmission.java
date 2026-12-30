package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord.Line;

/**
 * Required C calculation capability, not a request DTO or a default producer. Implementations must
 * stabilize the full room roster using reviewed early source locks, acquire the complete sorted
 * billing-guard set (including unselected co-residents), then lock/read Finance sources in the
 * agreed order. Retain all guards until the outer transaction ends. The caller already holds the
 * required early identity/student locks; scope expansion must fail/retry the outer attempt rather
 * than acquire an earlier tier late. The production implementation is {@link
 * ManageMonthlyChargeAdmissionHandler}: real residency (C-09) and housing (FC-6) rent, with utility
 * reported unavailable until a reviewed producer lists every resident of a room.
 */
@FunctionalInterface
public interface MonthlyChargeAdmission {
  record Calculation(
      UUID studentId,
      LocalDate month,
      Instant calculatedAt,
      List<Line> lines,
      String sourceBasisJson,
      String coverageJson) {
    public Calculation {
      Objects.requireNonNull(studentId);
      Objects.requireNonNull(month);
      Objects.requireNonNull(calculatedAt);
      lines = List.copyOf(lines);
      Objects.requireNonNull(sourceBasisJson);
      Objects.requireNonNull(coverageJson);
      if (month.getDayOfMonth() != 1
          || calculatedAt.getNano() % 1000 != 0
          || lines.stream().anyMatch(l -> !l.serviceMonth().equals(month))
          || lines.stream().map(Line::id).distinct().count() != lines.size())
        throw new IllegalArgumentException(
            "Invalid server calculated charge scope or line identities");
    }
  }

  /** Guard the complete selected/contributor scope; calculate exactly the pending subset. */
  List<Calculation> admit(LocalDate month, Set<UUID> selectedStudents, Set<UUID> pendingStudents);

  /**
   * G-3 (a) of record 29: called by the issuer under the guards {@link #admit} took, after its last
   * read and before it writes; throws when a source the calculations rest on has changed since (the
   * effective housing revision, which housing changes without a Finance guard). The default has
   * nothing to re-check: a calculation that retained no such source.
   */
  default void recheck(LocalDate month, List<Calculation> calculations) {}
}
