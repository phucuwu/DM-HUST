package vn.edu.hust.dmhust.modules.finance.application.metering;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.*;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.RequestWriteRepository;

class ReadingImportCommandsTest {
  private final Instant at = Instant.parse("2026-12-01T00:00:00Z");
  private final UUID actor = UUID.randomUUID(),
      source = UUID.randomUUID(),
      request = UUID.randomUUID();
  private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
  private final RequestWriteRepository requests = mock(RequestWriteRepository.class);
  private final ReadingImportProcessor processor = mock(ReadingImportProcessor.class);
  private final AtomicReference<String> response = new AtomicReference<>();

  private ReadingImportCommands commands() {
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    when(requests.claim(any())).thenAnswer(i -> Optional.ofNullable(response.get()));
    doAnswer(
            i -> {
              response.set(i.getArgument(1));
              return null;
            })
        .when(requests)
        .complete(any(), anyString());
    return new ReadingImportCommands(
        manager,
        Clock.fixed(at, ZoneOffset.UTC),
        requests,
        processor,
        JsonMapper.builder().build());
  }

  @BeforeEach
  void context() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
  }

  @AfterEach
  void clear() {
    TransactionSynchronizationManager.clear();
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void stageReplayRetainsOriginalSnapshotAndDoesNotRunTheNowStaleProcessorAgain() {
    var staged =
        new ReadingImport(
            UUID.randomUUID(),
            null,
            source,
            "a".repeat(64),
            actor,
            at,
            0,
            ReadingImport.Outcome.VALIDATED,
            null,
            null,
            List.of(new ReadingImport.RowReport(0, ReadingImport.Status.VALID, null)));
    when(processor.stage(any(), eq(source), isNull(), eq(actor)))
        .thenReturn(staged)
        .thenThrow(new IllegalStateException("Stale second execution"));
    var commands = commands();
    assertThat(commands.stage(actor, request, source, null)).isEqualTo(staged);
    assertThat(commands.stage(actor, request, source, null)).isEqualTo(staged);
    verify(processor, times(1)).stage(any(), eq(source), isNull(), eq(actor));
    verify(requests, times(1)).complete(any(), anyString());
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-03")
  void acceptanceReplayReturnsTheOriginalCanonicalRowsWithoutAnotherEffect() {
    UUID id = UUID.randomUUID();
    var accepted =
        new ReadingImportAcceptance(
            id,
            List.of(
                new ReadingImportAcceptance.Row(
                    0, UUID.randomUUID(), ReadingImport.Status.DUPLICATE)));
    when(processor.accept(id, 0, actor))
        .thenReturn(accepted)
        .thenThrow(new IllegalStateException("Stale second execution"));
    var commands = commands();
    assertThat(commands.accept(actor, request, id, 0)).isEqualTo(accepted);
    assertThat(commands.accept(actor, request, id, 0)).isEqualTo(accepted);
    verify(processor, times(1)).accept(id, 0, actor);
    verify(requests, times(1)).complete(any(), anyString());
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void missingOrReadOnlyCallerTransactionCannotReadAReplayOrRunAnEffect() {
    var commands = commands();
    TransactionSynchronizationManager.setActualTransactionActive(false);
    assertThatIllegalStateException()
        .isThrownBy(() -> commands.stage(actor, request, source, null));
    TransactionSynchronizationManager.setActualTransactionActive(true);
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);
    assertThatIllegalStateException()
        .isThrownBy(() -> commands.stage(actor, request, source, null));
    verifyNoInteractions(requests, processor);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void malformedCachedSnapshotFailsWithoutInventingAResponseOrRunningAnotherEffect() {
    response.set("{}");
    var commands = commands();
    assertThatThrownBy(() -> commands.stage(actor, request, source, null))
        .isInstanceOf(JacksonException.class);
    verifyNoInteractions(processor);
    verify(requests, never()).complete(any(), anyString());
  }
}
