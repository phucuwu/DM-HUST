package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.InvoiceWriteRepositoryAdapter;

class InvoiceWriteRepositoryAdapterTest {
  @Test
  @Tag("AC-S2-F15-007-02")
  void invoiceGuardsCannotBeAcquiredWithoutTheCallerWriteTransaction() {
    var jdbc = mock(NamedParameterJdbcOperations.class);
    assertThatIllegalStateException()
        .isThrownBy(() -> new InvoiceWriteRepositoryAdapter(jdbc).lock(Set.of()));
    verifyNoInteractions(jdbc);
  }
}
