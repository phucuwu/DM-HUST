package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.TariffWriteRepositoryAdapter;

class TariffAmendmentWriteRepositoryAdapterTest {
  @Test
  @Tag("AC-S2-F15-003-02")
  void amendmentCannotWriteOutsideCallerTransactionOrWithinReadOnlyTransaction() {
    var jdbc = mock(NamedParameterJdbcOperations.class);
    var write = new TariffWriteRepositoryAdapter(jdbc);
    UUID id = UUID.randomUUID();
    var old =
        new UtilityTariff.Rate(
            UUID.randomUUID(),
            Meter.Utility.WATER,
            LocalDate.of(2027, 1, 1),
            BigDecimal.ONE,
            1,
            false);
    var next =
        new UtilityTariff.Rate(
            old.assignmentId(), old.utility(), old.effectiveMonth(), BigDecimal.TEN, 2, false);
    var origin =
        new SourceCorrection(
            UUID.randomUUID(),
            "TARIFF",
            id,
            "1",
            "2",
            UUID.randomUUID(),
            "Evidence-linked supersession",
            UUID.randomUUID(),
            Instant.EPOCH);
    assertThatIllegalStateException().isThrownBy(() -> write.amend(id, old, next, origin));
    try {
      TransactionSynchronizationManager.setActualTransactionActive(true);
      TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);
      assertThatIllegalStateException().isThrownBy(() -> write.amend(id, old, next, origin));
    } finally {
      TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
      TransactionSynchronizationManager.setActualTransactionActive(false);
    }
    verifyNoInteractions(jdbc);
  }
}
