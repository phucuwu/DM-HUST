package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;

class ReadingSnapshotReadRepositoryAdapterTest {
  @Test
  @Tag("AC-S2-F15-002-08")
  void correctionSnapshotCannotQueryOutsideGuardedCallerWriteTransaction() {
    var jdbc = mock(NamedParameterJdbcOperations.class);
    var read = new ReadingSnapshotReadRepositoryAdapter(jdbc, JsonMapper.builder().build());
    UUID id = UUID.randomUUID();
    assertThatIllegalStateException().isThrownBy(() -> read.readForCorrection(List.of(), id));
    try {
      TransactionSynchronizationManager.setActualTransactionActive(true);
      TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);
      assertThatIllegalStateException().isThrownBy(() -> read.readForCorrection(List.of(), id));
    } finally {
      TransactionSynchronizationManager.clear();
    }
    verifyNoInteractions(jdbc);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-05")
  void requiresCallerWriteTransactionBeforeLocksOrSnapshotQueries() {
    var jdbc = mock(NamedParameterJdbcOperations.class);
    var snapshot = new ReadingSnapshotReadRepositoryAdapter(jdbc, JsonMapper.builder().build());
    var meters = new MeterWriteRepositoryAdapter(jdbc);
    assertThatIllegalStateException().isThrownBy(() -> snapshot.readFor(List.of()));
    assertThatIllegalStateException().isThrownBy(() -> meters.lock(Set.of(UUID.randomUUID())));
    try {
      TransactionSynchronizationManager.setActualTransactionActive(true);
      TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);
      assertThatIllegalStateException().isThrownBy(() -> snapshot.readFor(List.of()));
      assertThatIllegalStateException().isThrownBy(() -> meters.lock(Set.of(UUID.randomUUID())));
    } finally {
      TransactionSynchronizationManager.clear();
    }
    verifyNoInteractions(jdbc);
  }
}
