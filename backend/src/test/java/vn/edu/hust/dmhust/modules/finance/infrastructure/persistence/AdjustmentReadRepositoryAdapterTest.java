package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.UUID;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.AdjustmentReadRepositoryAdapter;

class AdjustmentReadRepositoryAdapterTest {
  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  void invalidAdjustmentHistoryPageCannotQueryOrOverflowAnIntegerOffset() {
    var jdbc = mock(NamedParameterJdbcOperations.class);
    var read = new AdjustmentReadRepositoryAdapter(jdbc);
    var invoice = UUID.randomUUID();
    assertThatIllegalArgumentException().isThrownBy(() -> read.history(invoice, -1, 20));
    assertThatIllegalArgumentException().isThrownBy(() -> read.history(invoice, 0, 0));
    assertThatIllegalArgumentException().isThrownBy(() -> read.history(invoice, 0, 101));
    verifyNoInteractions(jdbc);
  }
}
