package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigInteger;
import java.time.*;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import vn.edu.hust.dmhust.modules.finance.domain.ChargeAdjustment;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.AdjustmentWriteRepositoryAdapter;

class AdjustmentWriteRepositoryAdapterTest {
  @Test
  @Tag("AC-S2-F15-007-01")
  void metadataAndAdjustedChargeBoundsRejectZeroNegativeFinalChargeAndInvalidTime() {
    var at = Instant.parse("2026-12-01T00:00:00Z");
    var month = LocalDate.of(2026, 11, 1);
    UUID id = UUID.randomUUID(),
        invoice = UUID.randomUUID(),
        actor = UUID.randomUUID(),
        origin = UUID.randomUUID();
    var credit =
        new ChargeAdjustment(
            id,
            invoice,
            BigInteger.TEN.negate(),
            "Actual corrected charge",
            actor,
            at,
            month,
            origin,
            1);
    credit.validateCharges(BigInteger.TEN);
    assertThatIllegalArgumentException().isThrownBy(() -> credit.validateCharges(BigInteger.ONE));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            new ChargeAdjustment(
                id, invoice, BigInteger.ZERO, "Reason", actor, at, month, origin, 1));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            new ChargeAdjustment(id, invoice, BigInteger.ONE, " ", actor, at, month, origin, 1));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            new ChargeAdjustment(
                id, invoice, BigInteger.ONE, "Reason", actor, at.plusNanos(1), month, origin, 1));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            new ChargeAdjustment(
                id, invoice, BigInteger.ONE, "Reason", actor, at, month.plusDays(1), origin, 1));
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  void adjustmentCannotWriteWithoutCallerTransactionOrInventAPublication() {
    var jdbc = mock(NamedParameterJdbcOperations.class);
    var value =
        new ChargeAdjustment(
            UUID.randomUUID(),
            UUID.randomUUID(),
            BigInteger.ONE,
            "Actual correction",
            UUID.randomUUID(),
            Instant.parse("2026-12-01T00:00:00Z"),
            LocalDate.of(2026, 11, 1),
            UUID.randomUUID(),
            1);
    assertThatIllegalStateException()
        .isThrownBy(() -> new AdjustmentWriteRepositoryAdapter(jdbc).insert(value, BigInteger.TEN));
    verifyNoInteractions(jdbc);
  }
}
