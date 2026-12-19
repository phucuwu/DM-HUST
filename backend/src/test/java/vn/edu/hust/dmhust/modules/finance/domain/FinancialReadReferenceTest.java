package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.*;

class FinancialReadReferenceTest {
  private final Instant at = Instant.parse("2026-12-01T00:00:00Z");

  @Test
  @Tag("AC-S2-F15-008-03")
  void rejectsUnrepresentableOrFutureCutsWithoutRoundingOrGuessingScope() {
    for (var time : java.util.List.of(at.plusNanos(1), at.plusSeconds(1)))
      assertThatIllegalArgumentException()
          .isThrownBy(() ->
              new FinancialReadReference(UUID.randomUUID(), time, 0, "a".repeat(64), at, null));
    assertThatIllegalArgumentException()
        .isThrownBy(
            () -> new FinancialReadReference(UUID.randomUUID(), at, -1, "a".repeat(64), at, null));
    assertThatIllegalArgumentException()
        .isThrownBy(
            () -> new FinancialReadReference(UUID.randomUUID(), at, 0, "unknown", at, null));
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  void zeroIsARealEmptyLedgerCutAndValuesRemainExact() {
    var id = UUID.randomUUID();
    var ref = new FinancialReadReference(id, at, 0, "a".repeat(64), at, null);
    assertThat(ref.id()).isEqualTo(id);
    assertThat(ref.ledgerRevision()).isZero();
    assertThat(ref.asOf()).isEqualTo(at);
  }
}
