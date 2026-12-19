package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.UtilityCorrectionTargetReadRepositoryAdapter;

class UtilityCorrectionTargetReadRepositoryAdapterTest {
  @AfterEach
  void clear() {
    TransactionSynchronizationManager.setActualTransactionActive(false);
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
  }

  @Test
  @Tag("AC-S2-F15-007-02")
  void discoveryRequiresWriteTransactionAndEmptyScopeNeverMeansEveryInvoice() {
    var jdbc = mock(NamedParameterJdbcOperations.class);
    var repository = new UtilityCorrectionTargetReadRepositoryAdapter(jdbc);
    var start = LocalDate.of(2027, 1, 1);
    assertThatIllegalStateException()
        .isThrownBy(() ->
            repository.issuedTargets(Set.of(), Meter.Utility.WATER, start, start.plusMonths(1)));
    TransactionSynchronizationManager.setActualTransactionActive(true);
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);
    assertThatIllegalStateException()
        .isThrownBy(() ->
            repository.issuedTargets(Set.of(), Meter.Utility.WATER, start, start.plusMonths(1)));
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
    assertThat(repository.issuedTargets(Set.of(), Meter.Utility.WATER, start, start.plusMonths(1)))
        .isEmpty();
    verifyNoInteractions(jdbc);
  }
}
