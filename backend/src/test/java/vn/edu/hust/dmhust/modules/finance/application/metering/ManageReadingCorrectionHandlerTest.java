package vn.edu.hust.dmhust.modules.finance.application.metering;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.transaction.support.*;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadCorrectionResultScopeHandler;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceRequest;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;

class ManageReadingCorrectionHandlerTest {
  private static final Instant AT = Instant.parse("2026-12-01T00:00:00Z");
  private static final LocalDate MONTH = LocalDate.of(2026, 11, 1);
  private final RequestWriteRepository requests = mock(RequestWriteRepository.class);
  private final FinanceBillingGuard guard = mock(FinanceBillingGuard.class);
  private final MeterWriteRepository meters = mock(MeterWriteRepository.class);
  private final ReadingReadRepository readings = mock(ReadingReadRepository.class);
  private final ReadReadingCorrectionSourceHandler sources =
      new ReadReadingCorrectionSourceHandler(
          readings,
          mock(EvidenceReadRepository.class),
          mock(ReadingSnapshotReadRepository.class),
          Clock.fixed(AT, ZoneOffset.UTC));
  private final ReadCorrectionResultScopeHandler scopes =
      new ReadCorrectionResultScopeHandler(
          mock(BillingIssueSelectionReadRepository.class),
          mock(UtilityCorrectionTargetReadRepository.class),
          mock(UnissuedUtilityCorrectionTargetReadRepository.class));
  private final SourceCorrectionWriteRepository origins =
      mock(SourceCorrectionWriteRepository.class);
  private final ReadingWriteRepository writes = mock(ReadingWriteRepository.class);
  private final JsonMapper json = JsonMapper.builder().build();
  private final ManageReadingCorrectionHandler handler =
      new ManageReadingCorrectionHandler(
          manager(),
          Clock.fixed(AT, ZoneOffset.UTC),
          requests,
          guard,
          meters,
          readings,
          sources,
          scopes,
          origins,
          writes,
          json,
          entry -> {});

  private static org.springframework.transaction.PlatformTransactionManager manager() {
    var manager = mock(org.springframework.transaction.PlatformTransactionManager.class);
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    return manager;
  }

  @AfterEach
  void clear() {
    TransactionSynchronizationManager.clear();
  }

  private ManageReadingCorrectionHandler.Command command(Set<UUID> students, String value) {
    var keys = new HashSet<ReadCorrectionResultScopeHandler.Key>();
    students.forEach(s -> keys.add(new ReadCorrectionResultScopeHandler.Key(s, MONTH)));
    return new ManageReadingCorrectionHandler.Command(
        UUID.fromString("00000000-0000-0000-0000-000000000001"),
        UUID.fromString("00000000-0000-0000-0000-000000000002"),
        UUID.fromString("00000000-0000-0000-0000-000000000003"),
        1,
        Instant.parse("2026-11-15T00:00:00Z"),
        new BigDecimal(value),
        UUID.fromString("00000000-0000-0000-0000-000000000004"),
        "Synthetic misread",
        new ReadCorrectionResultScopeHandler.Request(
            Set.of(UUID.fromString("00000000-0000-0000-0000-000000000005")),
            Meter.Utility.WATER,
            MONTH,
            MONTH.plusMonths(1),
            keys),
        "a".repeat(64));
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-007-02")
  void commandRequiresCallerTransactionAndValidatesInputBeforeAnyRepository() {
    assertThatIllegalStateException()
        .isThrownBy(() -> handler.correct(command(Set.of(), "21"), null))
        .withMessageContaining("write transaction");
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            new ManageReadingCorrectionHandler.Command(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                1,
                AT,
                BigDecimal.ONE,
                UUID.randomUUID(),
                " ",
                command(Set.of(), "1").scope(),
                "a".repeat(64)));
    verifyNoInteractions(requests, guard, meters, readings, origins, writes);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-007-02")
  void replayReturnsTheOriginalOutcomeBeforeGuardsSourcesOrEffects() throws Exception {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    var original =
        new ManageReadingCorrectionHandler.Outcome(
            UUID.fromString("00000000-0000-0000-0000-000000000003"),
            UUID.randomUUID(),
            1,
            2,
            Instant.parse("2026-11-15T00:00:00Z"),
            "21",
            AT,
            "b".repeat(64),
            List.of(),
            List.of());
    when(requests.claim(any())).thenReturn(Optional.of(json.writeValueAsString(original)));
    var replay =
        handler.correct(
            command(Set.of(), "21"),
            facts -> {
              throw new AssertionError("Effect must not run on replay");
            });
    assertThat(replay).isEqualTo(original);
    verifyNoInteractions(guard, meters, readings, origins, writes);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-007-02")
  void fingerprintBindsReplacementFactsAndOversizedScopeIsRefusedBeforeGuards() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    var keys = new ArrayList<FinanceRequest>();
    when(requests.claim(any()))
        .thenAnswer(i -> {
          keys.add(i.getArgument(0));
          throw new IllegalArgumentException("IDEMPOTENCY_CONFLICT");
        });
    assertThatIllegalArgumentException()
        .isThrownBy(() -> handler.correct(command(Set.of(), "21"), null));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> handler.correct(command(Set.of(), "21.000"), null));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> handler.correct(command(Set.of(), "22"), null));
    assertThat(keys.get(0).payloadSha256()).isEqualTo(keys.get(1).payloadSha256());
    assertThat(keys.get(0).payloadSha256()).isNotEqualTo(keys.get(2).payloadSha256());
    assertThat(keys.get(0).operation()).isEqualTo(ManageReadingCorrectionHandler.OPERATION);

    reset(requests);
    when(requests.claim(any())).thenReturn(Optional.empty());
    var many = new HashSet<UUID>();
    for (int i = 0; i < 251; i++) many.add(UUID.randomUUID());
    assertThatThrownBy(() -> handler.correct(command(many, "21"), null))
        .isInstanceOfSatisfying(
            ReadCorrectionResultScopeHandler.ScopeRefusedException.class,
            e ->
                assertThat(e.refusal())
                    .isEqualTo(ReadCorrectionResultScopeHandler.Refusal.TOO_LARGE));
    verifyNoInteractions(guard, meters, readings, origins, writes);
  }

  private ManageReadingCorrectionHandler.Command withRollover(UUID rollover) {
    var c = command(Set.of(), "21");
    return new ManageReadingCorrectionHandler.Command(
        c.actor(),
        c.requestId(),
        c.readingId(),
        c.expectedRevision(),
        c.observedAt(),
        c.value(),
        c.evidenceReference(),
        c.reason(),
        c.scope(),
        c.expectedScopeToken(),
        rollover);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-002-06")
  void aReplacementRolloverProofIsBoundIntoTheFingerprintAndCannotBeTheCorrectionEvidence() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    var keys = new ArrayList<FinanceRequest>();
    when(requests.claim(any()))
        .thenAnswer(i -> {
          keys.add(i.getArgument(0));
          throw new IllegalArgumentException("IDEMPOTENCY_CONFLICT");
        });
    var proof = UUID.fromString("00000000-0000-0000-0000-000000000006");
    for (var c :
        List.of(
            command(Set.of(), "21"),
            withRollover(null),
            withRollover(proof),
            withRollover(UUID.fromString("00000000-0000-0000-0000-000000000007"))))
      assertThatIllegalArgumentException().isThrownBy(() -> handler.correct(c, null));
    // No proof keeps the fingerprint of a command written before ROLL-1; a named proof changes it.
    assertThat(keys.get(1).payloadSha256()).isEqualTo(keys.get(0).payloadSha256());
    assertThat(keys.get(2).payloadSha256()).isNotEqualTo(keys.get(0).payloadSha256());
    assertThat(keys.get(3).payloadSha256()).isNotEqualTo(keys.get(2).payloadSha256());
    // The CORRECTION evidence cannot double as the cycle proof.
    assertThatIllegalArgumentException()
        .isThrownBy(() -> withRollover(UUID.fromString("00000000-0000-0000-0000-000000000004")));
    verifyNoInteractions(guard, meters, readings, origins, writes);
  }
}
