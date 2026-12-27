package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.time.LocalDate;
import java.util.*;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;

/** Fail-closed admission for existing PREVIEW/NO_CHARGE results whose room scope is not typed. */
public interface UnissuedUtilityCorrectionTargetReadRepository {
  enum State {
    PREVIEW,
    NO_CHARGE
  }

  enum Reason {
    UNKNOWN_PERSISTED_SCOPE,
    TARGET_LIMIT_EXCEEDED
  }

  record Target(
      UUID resultId,
      UUID studentAccountId,
      LocalDate billingMonth,
      State state,
      long revision,
      UUID currentRevisionId) {
    public Target {
      Objects.requireNonNull(resultId);
      Objects.requireNonNull(studentAccountId);
      Objects.requireNonNull(billingMonth);
      Objects.requireNonNull(state);
      Objects.requireNonNull(currentRevisionId);
      if (billingMonth.getDayOfMonth() != 1 || revision < 1)
        throw new IllegalArgumentException("Invalid unresolved result identity");
    }
  }

  /** Bounded diagnostic sample; it is never a complete/accepted correction target set. */
  final class ScopeUnavailableException extends IllegalStateException {
    private final Reason reason;
    private final List<Target> sample;

    public ScopeUnavailableException(Reason reason, List<Target> sample) {
      super("Persisted unissued utility correction scope is unavailable");
      this.reason = Objects.requireNonNull(reason);
      this.sample = List.copyOf(sample);
      if (this.sample.isEmpty() || this.sample.size() > 251)
        throw new IllegalArgumentException("Invalid unresolved target sample");
    }

    public Reason reason() {
      return reason;
    }

    public List<Target> sample() {
      return sample;
    }
  }

  /** Empty only when no candidates exist (or room scope is empty); otherwise typed refusal. */
  List<Target> targets(
      Set<UUID> roomIds, Meter.Utility utility, LocalDate fromMonth, LocalDate untilMonthExclusive);
}
