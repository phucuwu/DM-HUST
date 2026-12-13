package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.ReadingWriteRepositoryAdapter;

class ReadingCorrectionWriteRepositoryAdapterTest {
  @Test
  @Tag("AC-S2-F15-002-08")
  void correctionCannotWriteWithoutCallerTransactionOrWithinReadOnlyTransaction() {
    var jdbc = mock(NamedParameterJdbcOperations.class);
    var write = new ReadingWriteRepositoryAdapter(jdbc);
    UUID id = UUID.randomUUID();
    var value =
        new MeterReadingPolicy.Reading(UUID.randomUUID(), Instant.EPOCH, BigDecimal.ONE, "m3");
    var origin =
        new SourceCorrection(
            UUID.randomUUID(),
            "READING",
            id,
            "1",
            "2",
            UUID.randomUUID(),
            "Actual corrected observation",
            UUID.randomUUID(),
            Instant.EPOCH);
    assertThatIllegalStateException().isThrownBy(() -> write.correct(id, 1, value, origin));
    try {
      TransactionSynchronizationManager.setActualTransactionActive(true);
      TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);
      assertThatIllegalStateException().isThrownBy(() -> write.correct(id, 1, value, origin));
    } finally {
      TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
      TransactionSynchronizationManager.setActualTransactionActive(false);
    }
    verifyNoInteractions(jdbc);
  }
}
