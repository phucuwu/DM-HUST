package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.FinanceBillingGuardAdapter;

class FinanceBillingGuardAdapterTest {
  @AfterEach
  void clearContext() {
    TransactionSynchronizationManager.clear();
  }

  @Test
  @Tag("AC-S2-F15-009-02")
  void missingCallerTransactionDoesNotTouchDatabase() {
    var jdbc = mock(NamedParameterJdbcTemplate.class);
    assertThatIllegalStateException()
        .isThrownBy(() -> new FinanceBillingGuardAdapter(jdbc).lock(Set.of(new UUID(0, 1))));
    verifyNoInteractions(jdbc);
  }

  @Test
  @Tag("AC-S2-F15-009-02")
  void readOnlyTransactionCannotPretendToHoldAWriteGuard() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);
    var jdbc = mock(NamedParameterJdbcTemplate.class);
    assertThatIllegalStateException()
        .isThrownBy(() -> new FinanceBillingGuardAdapter(jdbc).lock(Set.of(new UUID(0, 1))));
    verifyNoInteractions(jdbc);
  }
}
