package vn.edu.hust.dmhust.modules.finance.application.meter;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.*;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy.Assignment;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;

class ManageMeterAssignmentHandlerTest {
  private final UUID actor = UUID.randomUUID(), request = UUID.randomUUID();
  private final UUID evidence = UUID.randomUUID();
  private final Instant at = Instant.parse("2026-12-01T00:00:00Z");
  private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
  private final RequestWriteRepository requests = mock(RequestWriteRepository.class);
  private final MeterAssignmentWriteRepository writes = mock(MeterAssignmentWriteRepository.class);
  private final Assignment assignment =
      new Assignment(
          UUID.randomUUID(),
          UUID.randomUUID(),
          Meter.Utility.ELECTRICITY,
          Instant.parse("2026-12-01T00:00:00Z"),
          null);

  @AfterEach
  void clear() {
    TransactionSynchronizationManager.setActualTransactionActive(false);
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
  }

  private ManageMeterAssignmentHandler handler() {
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    return new ManageMeterAssignmentHandler(
        manager, Clock.fixed(at, ZoneOffset.UTC), requests, writes, JsonMapper.builder().build());
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-006-05")
  void replayReturnsTheOriginalAssignmentAndInsertsOnlyOnce() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    var response = new AtomicReference<String>();
    when(requests.claim(any())).thenAnswer(i -> Optional.ofNullable(response.get()));
    doAnswer(
            i -> {
              response.set(i.getArgument(1));
              return null;
            })
        .when(requests)
        .complete(any(), anyString());
    var handler = handler();
    var first = handler.assign(actor, request, assignment, evidence);
    var replay = handler.assign(actor, request, assignment, evidence);
    assertThat(replay).isEqualTo(first);
    verify(writes, times(1))
        .insert(eq(first.assignmentId()), eq(assignment), eq(evidence), eq(actor), any());
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  void changedPayloadOnReplayIsRejectedAndNeedsAWriteTransaction() {
    var handler = handler();
    assertThatIllegalStateException()
        .isThrownBy(() -> handler.assign(actor, request, assignment, evidence));
    TransactionSynchronizationManager.setActualTransactionActive(true);
    var other =
        new Assignment(
            assignment.meterId(),
            assignment.roomId(),
            assignment.utility(),
            assignment.from().plusSeconds(60),
            null);
    var first = new AtomicReference<String>();
    when(requests.claim(any())).thenAnswer(i -> Optional.ofNullable(first.get()));
    doAnswer(
            i -> {
              first.set(i.getArgument(1));
              return null;
            })
        .when(requests)
        .complete(any(), anyString());
    handler.assign(actor, request, assignment, evidence);
    assertThatIllegalStateException()
        .isThrownBy(() -> handler.assign(actor, request, other, evidence));
  }
}
