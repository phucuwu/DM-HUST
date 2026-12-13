package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy.Assignment;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.MeterAssignmentWriteRepositoryAdapter;

class MeterAssignmentClosureAdapterTest {
  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-06")
  void closingAssignmentRequiresCallerWriteTransactionBeforeAnyDatabaseAccess() {
    var jdbc = mock(NamedParameterJdbcOperations.class);
    var adapter = new MeterAssignmentWriteRepositoryAdapter(jdbc);
    var at = Instant.parse("2026-12-01T00:00:00Z");
    var previous =
        new Assignment(
            UUID.randomUUID(), UUID.randomUUID(), Meter.Utility.WATER, at.minusSeconds(60), null);
    assertThatIllegalStateException()
        .isThrownBy(() ->
            adapter.close(
                UUID.randomUUID(),
                1,
                previous,
                at,
                UUID.randomUUID(),
                "Actual replacement",
                UUID.randomUUID(),
                at));
    verifyNoInteractions(jdbc);
  }
}
