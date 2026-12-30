package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord.Line;

/**
 * Required C calculation capability, not a request DTO or a default producer. Implementations take
 * the sorted billing guards of the selected students (the caller already holds their early
 * identity/student locks), then read sources and Finance snapshots in the agreed order, and retain
 * the guards until the outer transaction ends. Co-residents who were not selected are not guarded:
 * taking their {@code student} FK parent lock after a Finance tier is the FC-2 trap. Their part of
 * a room's utility is pinned by the room's roster revision instead, read again under the selected
 * guards at the end of {@link #admit} and in {@link #recheck}; a change refuses with {@link
 * SourceChanged} and the outer attempt is retried (record 31, FC-2). The production implementation
 * is {@link ManageMonthlyChargeAdmissionHandler}.
 */
@FunctionalInterface
public interface MonthlyChargeAdmission {
  /**
   * A source that a calculation rests on changed while it was being admitted or issued: the outer
   * transaction must roll back and the caller retries with a fresh admission. Still an {@link
   * IllegalStateException}, so an issuer that does not know it refuses as before.
   */
  final class SourceChanged extends IllegalStateException {
    private static final long serialVersionUID = 1L;

    /** Which pinned source changed. */
    public enum Source {
      EFFECTIVE_HOUSING,
      RESIDENCY_ROSTER
    }

    private final Source source;

    public SourceChanged(Source source, String message) {
      super(message);
      this.source = Objects.requireNonNull(source);
    }

    public Source source() {
      return source;
    }
  }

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
   * read and before it writes; throws {@link SourceChanged} when a source the calculations rest on
   * has changed since: the effective housing revision, which housing changes without a Finance
   * guard, and the roster revision of a room whose co-residents were not guarded. The default has
   * nothing to re-check: a calculation that retained no such source.
   */
  default void recheck(LocalDate month, List<Calculation> calculations) {}
}
