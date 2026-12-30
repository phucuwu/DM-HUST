package vn.edu.hust.dmhust.modules.finance.application.billing;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.springframework.transaction.*;
import org.springframework.transaction.support.*;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.port.read.BillingIssueSelectionReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.BillingIssueSelectionReadRepository.*;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.MonthResultWriteRepository.*;

class ManageBillingPrepareHandlerTest {
  private final UUID actor = UUID.randomUUID(),
      student = UUID.randomUUID(),
      result = UUID.randomUUID(),
      revision = UUID.randomUUID();
  private final LocalDate month = LocalDate.of(2026, 11, 1);
  private final Instant at = Instant.parse("2026-12-02T00:00:00Z");
  private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
  private final RequestWriteRepository requests = mock(RequestWriteRepository.class);
  private final BillingIssueSelectionReadRepository selections =
      mock(BillingIssueSelectionReadRepository.class);
  private final MonthlyChargeAdmission admission = mock(MonthlyChargeAdmission.class);
  private final FinanceBillingGuard guards = mock(FinanceBillingGuard.class);
  private final MonthResultWriteRepository writes = mock(MonthResultWriteRepository.class);
  private final BillingBatchWriteRepository batches = mock(BillingBatchWriteRepository.class);

  private Selection missing() {
    return new Selection(student, month, State.MISSING, null, 0, null, null, null, null, null);
  }

  private Selection preview() {
    return new Selection(
        student, month, State.PREVIEW, result, 1, revision, null, null, null, null);
  }

  private MonthlyChargeAdmission.Calculation calculation(UUID id) {
    return new MonthlyChargeAdmission.Calculation(
        id,
        month,
        at,
        List.of(),
        "{\"source\":\"synthetic-held\"}",
        "{\"complete\":false,\"reasons\":[\"MISSING\"]}");
  }

  private ManageBillingPrepareHandler handler(Clock clock) {
    return new ManageBillingPrepareHandler(
        manager,
        clock,
        ZoneId.of("Asia/Ho_Chi_Minh"),
        requests,
        selections,
        admission,
        guards,
        writes,
        batches,
        JsonMapper.builder().build());
  }

  @BeforeEach
  void command() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    when(requests.claim(any())).thenReturn(Optional.empty());
    when(selections.read(month, Set.of(student)))
        .thenReturn(List.of(missing()), List.of(missing()), List.of(preview()));
    when(admission.admit(month, Set.of(student), Set.of(student)))
        .thenReturn(List.of(calculation(student)));
    when(writes.savePreviews(any(), eq(actor), eq(at)))
        .thenReturn(
            List.of(new SavedPreview(result, student, month, 1, "PREVIEW", revision, false)));
  }

  @AfterEach
  void clear() {
    TransactionSynchronizationManager.setActualTransactionActive(false);
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-04")
  @Tag("AC-S2-F15-006-05")
  void storesOnlyServerGeneratedHeldBasisAndReplaysWithoutRefreshingSources() {
    var cache = new AtomicReference<String>();
    var request = UUID.randomUUID();
    when(requests.claim(any())).thenAnswer(inv -> Optional.ofNullable(cache.get()));
    doAnswer(
            inv -> {
              cache.set(inv.getArgument(1));
              return null;
            })
        .when(requests)
        .complete(any(), anyString());
    var handler = handler(Clock.fixed(at, ZoneOffset.UTC));
    var prepared = handler.prepare(actor, request, month, Set.of(student));
    assertThat(prepared.results())
        .singleElement()
        .satisfies(r -> assertThat(r.state()).isEqualTo("PREVIEW"));
    assertThat(handler.prepare(actor, request, month, Set.of(student))).isEqualTo(prepared);
    var previews = org.mockito.ArgumentCaptor.forClass(List.class);
    verify(writes).savePreviews(previews.capture(), eq(actor), eq(at));
    var value = (Preview) previews.getValue().getFirst();
    assertThat(value.basisJson()).contains("F15-SOURCE-ADMISSION-v1", "sourceFingerprint");
    assertThat(value.sourceCoverageJson()).contains("\"complete\":false");
    var order = inOrder(admission, guards, writes);
    order.verify(admission).admit(month, Set.of(student), Set.of(student));
    order.verify(guards).lock(Set.of(student));
    order.verify(writes).savePreviews(any(), eq(actor), eq(at));
    verify(admission, times(1)).admit(any(), any(), any());
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-04")
  void completedNoChargeIsPreservedWithoutAnySourceOrWriteDependency() {
    var done =
        new Selection(student, month, State.NO_CHARGE, result, 2, revision, null, null, null, null);
    when(selections.read(month, Set.of(student))).thenReturn(List.of(done));
    var output =
        handler(Clock.fixed(at, ZoneOffset.UTC))
            .prepare(actor, UUID.randomUUID(), month, Set.of(student));
    assertThat(output.results())
        .singleElement()
        .satisfies(r -> {
          assertThat(r.preservedCompleted()).isTrue();
          assertThat(r.currentRevisionId()).isEqualTo(revision);
        });
    verifyNoInteractions(admission, writes);
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-04")
  void missingOrForeignServerScopeAndChangedSelectionNeverWriteAPreview() {
    for (var values :
        List.of(
            List.<MonthlyChargeAdmission.Calculation>of(),
            List.of(calculation(UUID.randomUUID())))) {
      when(selections.read(month, Set.of(student))).thenReturn(List.of(missing()));
      when(admission.admit(month, Set.of(student), Set.of(student))).thenReturn(values);
      assertThatIllegalStateException()
          .isThrownBy(() ->
              handler(Clock.fixed(at, ZoneOffset.UTC))
                  .prepare(actor, UUID.randomUUID(), month, Set.of(student)));
    }
    when(selections.read(month, Set.of(student)))
        .thenReturn(List.of(missing()), List.of(preview()));
    when(admission.admit(month, Set.of(student), Set.of(student)))
        .thenReturn(List.of(calculation(student)));
    assertThatIllegalStateException()
        .isThrownBy(() ->
            handler(Clock.fixed(at, ZoneOffset.UTC))
                .prepare(actor, UUID.randomUUID(), month, Set.of(student)))
        .withMessageContaining("changed during source admission");
    verifyNoInteractions(writes);
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-04")
  void unendedMonthDoesNotAskForSyntheticClosingFacts() {
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            handler(Clock.fixed(Instant.parse("2026-11-30T16:59:59Z"), ZoneOffset.UTC))
                .prepare(actor, UUID.randomUUID(), month, Set.of(student)));
    verifyNoInteractions(admission, writes);
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-05")
  void retainsOneBatchWithItsCasesBeforeCompletingAndAReplayKeepsTheBatchId() {
    var cache = new AtomicReference<String>();
    var request = UUID.randomUUID();
    when(requests.claim(any())).thenAnswer(inv -> Optional.ofNullable(cache.get()));
    doAnswer(
            inv -> {
              cache.set(inv.getArgument(1));
              return null;
            })
        .when(requests)
        .complete(any(), anyString());
    var handler = handler(Clock.fixed(at, ZoneOffset.UTC));
    var prepared = handler.prepare(actor, request, month, Set.of(student));
    var saved = org.mockito.ArgumentCaptor.forClass(BillingBatchWriteRepository.Batch.class);
    var order = inOrder(writes, batches, requests);
    order.verify(writes).savePreviews(any(), eq(actor), eq(at));
    order.verify(batches).save(saved.capture());
    order.verify(requests).complete(any(), anyString());
    var batch = saved.getValue();
    assertThat(batch.id()).isEqualTo(prepared.batchId());
    assertThat(batch.revision()).isEqualTo(prepared.batchRevision());
    assertThat(batch.preparedBy()).isEqualTo(actor);
    assertThat(batch.preparedAt()).isEqualTo(at);
    assertThat(batch.request().requestId()).isEqualTo(request);
    assertThat(batch.cases())
        .singleElement()
        .isEqualTo(
            new BillingBatchWriteRepository.Case(student, result, 1, revision, "PREVIEW", false));
    var replay = handler.prepare(actor, request, month, Set.of(student));
    assertThat(replay.batchId()).isEqualTo(prepared.batchId());
    verify(batches, times(1)).save(any());
  }
}
