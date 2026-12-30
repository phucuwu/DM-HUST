package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.finance.domain.FinalChargePolicy.Month;
import vn.edu.hust.dmhust.modules.finance.domain.FinalChargePolicy.State;

class FinalChargePolicyTest {
  private static final LocalDate OCT = LocalDate.of(2026, 10, 1);
  private static final LocalDate NOV = LocalDate.of(2026, 11, 1);
  private static final LocalDate DEC = LocalDate.of(2026, 12, 1);
  private final FinalChargePolicy policy = new FinalChargePolicy();

  @Test
  @Tag("AC-S2-F15-009-02")
  void onlyIssuedOrNoChargeResultsResolveAMonthAndAPreviewNeverDoes() {
    var result =
        policy.evaluate(
            Set.of(OCT, NOV, DEC),
            List.of(
                new Month(OCT, State.ISSUED, true, true),
                new Month(NOV, State.PREVIEW, true, true)));
    assertThat(result.unresolved()).containsExactly(NOV, DEC);
    assertThat(result.inconsistent()).isEmpty();
    assertThat(result.complete()).isFalse();

    var done =
        policy.evaluate(
            Set.of(OCT, NOV),
            List.of(
                new Month(OCT, State.ISSUED, true, true),
                new Month(NOV, State.NO_CHARGE, false, true)));
    assertThat(done.complete()).isTrue();
  }

  @Test
  @Tag("AC-S2-F15-009-02")
  void contradictoryResultsAreInconsistentNotResolved() {
    var result =
        policy.evaluate(
            Set.of(OCT, NOV, DEC),
            List.of(
                new Month(OCT, State.ISSUED, false, true),
                new Month(NOV, State.NO_CHARGE, true, true),
                new Month(DEC, State.ISSUED, true, false)));
    assertThat(result.inconsistent()).containsExactly(OCT, NOV, DEC);
    assertThat(result.unresolved()).isEmpty();
    assertThat(result.complete()).isFalse();
  }

  @Test
  @Tag("AC-S2-F15-009-02")
  void scopeMustBeBoundedAlignedAndCoverEveryResult() {
    assertThatIllegalArgumentException().isThrownBy(() -> policy.evaluate(Set.of(), List.of()));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> policy.evaluate(Set.of(LocalDate.of(2026, 10, 2)), List.of()));
    var tooMany = new HashSet<LocalDate>();
    for (int i = 0; i <= FinalChargePolicy.MAX_MONTHS; i++) tooMany.add(OCT.plusMonths(i));
    assertThatIllegalArgumentException().isThrownBy(() -> policy.evaluate(tooMany, List.of()));
    assertThatIllegalStateException()
        .isThrownBy(
            () -> policy.evaluate(Set.of(OCT), List.of(new Month(NOV, State.ISSUED, true, true))));
    assertThatIllegalStateException()
        .isThrownBy(() ->
            policy.evaluate(
                Set.of(OCT),
                List.of(
                    new Month(OCT, State.ISSUED, true, true),
                    new Month(OCT, State.NO_CHARGE, false, true))));
  }
}
