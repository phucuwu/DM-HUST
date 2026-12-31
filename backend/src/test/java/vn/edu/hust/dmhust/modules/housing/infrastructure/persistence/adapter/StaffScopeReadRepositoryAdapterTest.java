package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import vn.edu.hust.dmhust.modules.housing.application.port.read.StaffScopeRow;

/** {@code lockedScopeOf} never returns a non-empty scope it holds no lock on (C-03, 07 X-3). */
class StaffScopeReadRepositoryAdapterTest {

  private static final UUID ACCOUNT = UUID.randomUUID();
  private static final UUID BUILDING = UUID.randomUUID();

  private final NamedParameterJdbcOperations jdbc = mock(NamedParameterJdbcOperations.class);
  private final StaffScopeReadRepositoryAdapter adapter = new StaffScopeReadRepositoryAdapter(jdbc);

  @Test
  @Tag("AC-S2-F12-008-04")
  void aFirstAssignmentCommittedBetweenTheLockAndTheReadIsLockedAndReadAgain() {
    // No staff_scope row at the first lock; the assignment and its row commit before the read.
    when(jdbc.queryForList(anyString(), any(SqlParameterSource.class), eq(UUID.class)))
        .thenReturn(List.of(), List.of(ACCOUNT));
    when(jdbc.queryForObject(anyString(), any(SqlParameterSource.class), any(RowMapper.class)))
        .thenReturn(new StaffScopeRow(Set.of(BUILDING), 1));

    StaffScopeRow scope = adapter.lockedScopeOf(ACCOUNT);

    assertThat(scope.buildings()).containsExactly(BUILDING);
    verify(jdbc, times(2)).queryForList(anyString(), any(SqlParameterSource.class), eq(UUID.class));
  }

  @Test
  @Tag("AC-S2-F12-008-04")
  void buildingsWithoutAScopeRowFailInsteadOfLoopingOrReturningAnUnlockedScope() {
    when(jdbc.queryForList(anyString(), any(SqlParameterSource.class), eq(UUID.class)))
        .thenReturn(List.of());
    when(jdbc.queryForObject(anyString(), any(SqlParameterSource.class), any(RowMapper.class)))
        .thenReturn(new StaffScopeRow(Set.of(BUILDING), 0));

    // The time limit only ends a loop that never stops; it says nothing about speed.
    assertTimeoutPreemptively(
        Duration.ofSeconds(10),
        () ->
            assertThatThrownBy(() -> adapter.lockedScopeOf(ACCOUNT))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(ACCOUNT.toString())
                .hasMessageContaining("staff_scope"));
    verify(jdbc, times(2)).queryForList(anyString(), any(SqlParameterSource.class), eq(UUID.class));
  }

  @Test
  @Tag("AC-S2-F12-008-04")
  void anAccountWithoutAScopeRowAndWithoutBuildingsIsReadOnce() {
    when(jdbc.queryForList(anyString(), any(SqlParameterSource.class), eq(UUID.class)))
        .thenReturn(List.of());
    when(jdbc.queryForObject(anyString(), any(SqlParameterSource.class), any(RowMapper.class)))
        .thenReturn(new StaffScopeRow(Set.of(), 0));

    assertThat(adapter.lockedScopeOf(ACCOUNT).buildings()).isEmpty();
    verify(jdbc, times(1)).queryForList(anyString(), any(SqlParameterSource.class), eq(UUID.class));
  }
}
