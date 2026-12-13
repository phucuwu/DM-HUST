package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.TariffHistoryReadRepositoryAdapter;

class TariffHistoryReadRepositoryAdapterTest {
  @Test
  @Tag("AC-S2-F15-003-02")
  void invalidHistoryPageCannotQueryOrOverflowOffset() {
    var jdbc = mock(NamedParameterJdbcOperations.class);
    var read = new TariffHistoryReadRepositoryAdapter(jdbc);
    UUID id = UUID.randomUUID();
    assertThatIllegalArgumentException().isThrownBy(() -> read.read(id, -1, 20));
    assertThatIllegalArgumentException().isThrownBy(() -> read.read(id, 0, 0));
    assertThatIllegalArgumentException().isThrownBy(() -> read.read(id, 0, 101));
    verifyNoInteractions(jdbc);
  }
}
