package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.MeterAssignmentReadRepositoryAdapter;

class MeterAssignmentReadRepositoryAdapterTest {
  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-08")
  void invalidAssignmentHistoryPageCannotQueryTheDatabase() {
    var jdbc = mock(NamedParameterJdbcOperations.class);
    var read = new MeterAssignmentReadRepositoryAdapter(jdbc);
    var id = UUID.randomUUID();
    assertThatIllegalArgumentException().isThrownBy(() -> read.history(id, -1, 20));
    assertThatIllegalArgumentException().isThrownBy(() -> read.history(id, 0, 0));
    assertThatIllegalArgumentException().isThrownBy(() -> read.history(id, 0, 101));
    verifyNoInteractions(jdbc);
  }
}
