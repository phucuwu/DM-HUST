package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.SourceCorrection;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.SourceCorrectionWriteRepositoryAdapter;

class SourceCorrectionWriteRepositoryAdapterTest {
  @Test
  @Tag("AC-S2-F15-002-08")
  void originCannotEscapeMissingOrReadOnlyCallerTransaction() {
    var jdbc = mock(NamedParameterJdbcOperations.class);
    var write = new SourceCorrectionWriteRepositoryAdapter(jdbc);
    var correction =
        new SourceCorrection(
            UUID.randomUUID(),
            "READING",
            UUID.randomUUID(),
            "1",
            "2",
            UUID.randomUUID(),
            "Actual observation correction",
            UUID.randomUUID(),
            Instant.EPOCH);
    assertThatIllegalStateException().isThrownBy(() -> write.insert(correction));
    try {
      TransactionSynchronizationManager.setActualTransactionActive(true);
      TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);
      assertThatIllegalStateException().isThrownBy(() -> write.insert(correction));
    } finally {
      TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
      TransactionSynchronizationManager.setActualTransactionActive(false);
    }
    verifyNoInteractions(jdbc);
  }
}
