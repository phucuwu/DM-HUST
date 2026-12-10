package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceRequest;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.RequestWriteRepositoryAdapter;

class RequestWriteRepositoryAdapterTest {
  private FinanceRequest request() {
    return new FinanceRequest(
        UUID.randomUUID(), "ISSUE", "batch", UUID.randomUUID(), "a".repeat(64), Instant.EPOCH);
  }

  @Test
  @Tag("AC-S2-F15-006-05")
  void requiresCallerWriteTransactionBeforeAnyClaimOrCompletion() {
    var jdbc = mock(NamedParameterJdbcOperations.class);
    var adapter = new RequestWriteRepositoryAdapter(jdbc, JsonMapper.builder().build());
    var request = request();
    assertThatIllegalStateException().isThrownBy(() -> adapter.claim(request));
    assertThatIllegalStateException().isThrownBy(() -> adapter.complete(request, "{}"));
    try {
      TransactionSynchronizationManager.setActualTransactionActive(true);
      TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);
      assertThatIllegalStateException().isThrownBy(() -> adapter.claim(request));
      assertThatIllegalStateException().isThrownBy(() -> adapter.complete(request, "{}"));
    } finally {
      TransactionSynchronizationManager.clear();
    }
    verifyNoInteractions(jdbc);
  }

  @Test
  @Tag("AC-S2-F15-006-05")
  void rejectsNonObjectAmbiguousOrTrailingResponseBeforeDatabaseAccess() {
    var jdbc = mock(NamedParameterJdbcOperations.class);
    var adapter = new RequestWriteRepositoryAdapter(jdbc, JsonMapper.builder().build());
    var request = request();
    try {
      TransactionSynchronizationManager.setActualTransactionActive(true);
      for (var invalid :
          new String[] {"null", "[]", "\"ok\"", "{\"id\":1,\"id\":2}", "{}{}", "invalid"})
        assertThatIllegalArgumentException().isThrownBy(() -> adapter.complete(request, invalid));
    } finally {
      TransactionSynchronizationManager.clear();
    }
    verifyNoInteractions(jdbc);
  }
}
