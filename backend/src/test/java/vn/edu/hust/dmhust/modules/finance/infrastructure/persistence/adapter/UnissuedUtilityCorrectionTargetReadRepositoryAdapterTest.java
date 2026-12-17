package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.application.port.read.UnissuedUtilityCorrectionTargetReadRepository.*;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;

/** JDBC seam only; schema/filter/order proof belongs to the separate PostgreSQL IT. */
class UnissuedUtilityCorrectionTargetReadRepositoryAdapterTest {
  private final NamedParameterJdbcOperations jdbc = mock(NamedParameterJdbcOperations.class);
  private final UnissuedUtilityCorrectionTargetReadRepositoryAdapter adapter =
      new UnissuedUtilityCorrectionTargetReadRepositoryAdapter(jdbc);
  private static final LocalDate FROM = LocalDate.of(2026, 11, 1), UNTIL = FROM.plusMonths(1);
  private final Set<UUID> rooms = Set.of(UUID.randomUUID());

  @AfterEach
  void cleanup() {
    TransactionSynchronizationManager.setActualTransactionActive(false);
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
  }

  private Target target(State state, int ordinal) {
    return new Target(new UUID(0, ordinal), UUID.randomUUID(), FROM, state, 3, UUID.randomUUID());
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("BR-RT-03")
  void persistedPreviewAndNoChargeProduceTypedUnknownScopeInsteadOfEmptySuccess() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    var preview = target(State.PREVIEW, 1);
    var noCharge = target(State.NO_CHARGE, 2);
    when(jdbc.query(
            anyString(),
            any(SqlParameterSource.class),
            org.mockito.ArgumentMatchers.<RowMapper<Target>>any()))
        .thenReturn(List.of(preview, noCharge));
    assertThatThrownBy(() -> adapter.targets(rooms, Meter.Utility.WATER, FROM, UNTIL))
        .isInstanceOfSatisfying(
            ScopeUnavailableException.class,
            error -> {
              assertThat(error.reason()).isEqualTo(Reason.UNKNOWN_PERSISTED_SCOPE);
              assertThat(error.sample()).containsExactly(preview, noCharge);
              assertThatThrownBy(() -> error.sample().clear())
                  .isInstanceOf(UnsupportedOperationException.class);
            });
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("BR-RT-03")
  void overflowingUnknownResultsRejectTheWholeScopeWithAnExplicitBoundReason() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    var sample = new ArrayList<Target>();
    for (int i = 0; i < 251; i++) sample.add(target(State.PREVIEW, i + 1));
    when(jdbc.query(
            anyString(),
            any(SqlParameterSource.class),
            org.mockito.ArgumentMatchers.<RowMapper<Target>>any()))
        .thenReturn(sample);
    assertThatThrownBy(() -> adapter.targets(rooms, Meter.Utility.WATER, FROM, UNTIL))
        .isInstanceOfSatisfying(
            ScopeUnavailableException.class,
            error -> {
              assertThat(error.reason()).isEqualTo(Reason.TARGET_LIMIT_EXCEEDED);
              assertThat(error.sample()).hasSize(251);
            });
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("BR-RT-03")
  void discoveryRequiresCallerWriteTransactionAndValidExplicitScopeBeforeAnyQuery() {
    assertThatThrownBy(() -> adapter.targets(rooms, Meter.Utility.WATER, FROM, UNTIL))
        .isInstanceOf(IllegalStateException.class);
    TransactionSynchronizationManager.setActualTransactionActive(true);
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);
    assertThatThrownBy(() -> adapter.targets(rooms, Meter.Utility.WATER, FROM, UNTIL))
        .isInstanceOf(IllegalStateException.class);
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
    assertThatThrownBy(() -> adapter.targets(rooms, Meter.Utility.WATER, FROM.plusDays(1), UNTIL))
        .isInstanceOf(IllegalArgumentException.class);
    verifyNoInteractions(jdbc);
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("BR-RT-03")
  void emptyRoomScopeNeverExpandsToGlobalResultsAndAbsentCandidatesStayEmpty() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    assertThat(adapter.targets(Set.of(), Meter.Utility.WATER, FROM, UNTIL)).isEmpty();
    verifyNoInteractions(jdbc);
    when(jdbc.query(
            anyString(),
            any(SqlParameterSource.class),
            org.mockito.ArgumentMatchers.<RowMapper<Target>>any()))
        .thenReturn(List.of());
    assertThat(adapter.targets(rooms, Meter.Utility.WATER, FROM, UNTIL)).isEmpty();
    verify(jdbc)
        .query(
            anyString(),
            any(SqlParameterSource.class),
            org.mockito.ArgumentMatchers.<RowMapper<Target>>any());
  }
}
