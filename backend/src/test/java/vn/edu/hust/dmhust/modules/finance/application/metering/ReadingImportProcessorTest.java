package vn.edu.hust.dmhust.modules.finance.application.metering;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.*;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;

class ReadingImportProcessorTest {
  private static final Instant AT = Instant.parse("2026-12-01T00:00:00Z");
  private final UUID actor = UUID.randomUUID(),
      source = UUID.randomUUID(),
      meter = UUID.randomUUID();
  private final EvidenceReadRepository evidence = mock(EvidenceReadRepository.class);
  private final ImportReadRepository imports = mock(ImportReadRepository.class);
  private final ReadingSnapshotReadRepository snapshots = mock(ReadingSnapshotReadRepository.class);
  private final MeterWriteRepository meters = mock(MeterWriteRepository.class);
  private final ImportWriteRepository writes = mock(ImportWriteRepository.class);
  private final ReadingWriteRepository readings = mock(ReadingWriteRepository.class);
  private final ImportAcceptanceWriteRepository acceptances =
      mock(ImportAcceptanceWriteRepository.class);
  private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);

  private ReadingImportProcessor processor() {
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    return new ReadingImportProcessor(
        manager,
        Clock.fixed(AT, ZoneOffset.UTC),
        evidence,
        imports,
        snapshots,
        meters,
        writes,
        readings,
        acceptances,
        new ManualReadingSourceValidation(JsonMapper.builder().build()),
        entry -> {});
  }

  private FinanceEvidence source(String value) {
    return sourceRows(meter + "," + AT + "," + value + ",m3," + source + "\n");
  }

  private FinanceEvidence sourceRows(String rows) {
    var file =
        FinanceEvidence.create(
            source,
            FinanceEvidence.Kind.READING_SOURCE,
            "text/csv",
            ("meterId,observedAt,registerValue,unit,evidenceReference\n" + rows)
                .getBytes(StandardCharsets.UTF_8),
            actor,
            AT);
    when(evidence.find(source))
        .thenReturn(
            Optional.of(
                new EvidenceRow(
                    file.id(),
                    file.kind(),
                    file.sha256(),
                    file.sizeBytes(),
                    file.mediaType(),
                    file.actorId(),
                    file.createdAt(),
                    false)));
    when(evidence.content(source)).thenReturn(Optional.of(file.content()));
    return file;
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
  void invalidWholeFileStagesItsCompleteExceptionReportWithoutCanonicalWrites() {
    source("1e3");
    var staged = processor().stage(UUID.randomUUID(), source, null, actor);
    assertThat(staged.outcome()).isEqualTo(ReadingImport.Outcome.EXCEPTION);
    assertThat(staged.report())
        .singleElement()
        .satisfies(r -> {
          assertThat(r.row()).isZero();
          assertThat(r.status()).isEqualTo(ReadingImport.Status.EXCEPTION);
        });
    verify(writes).insert(staged);
    verifyNoInteractions(readings, acceptances, snapshots, meters);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void aMalformedRowDoesNotHideTheProblemsOfTheOtherRows() {
    UUID unknown = UUID.randomUUID();
    var known = Meter.create(meter, Meter.Utility.WATER, "m3", "WATER-1", null);
    var assigned =
        new MeterAssignmentPolicy.Assignment(
            meter, UUID.randomUUID(), Meter.Utility.WATER, AT.minusSeconds(60), null);
    sourceRows(
        "%1$s,%3$s,1e3,m3,%4$s\n%2$s,%3$s,5,m3,%4$s\n%1$s,%3$s,5,m3,%4$s\n"
            .formatted(meter, unknown, AT, source));
    when(meters.lock(any())).thenReturn(Set.of(meter));
    when(snapshots.readFor(any()))
        .thenReturn(
            new ReadingBatchPolicy.Snapshot(
                Map.of(meter, known),
                List.of(assigned),
                List.of(),
                Set.of(meter, unknown),
                Set.of(source),
                Map.of()));

    var staged = processor().stage(UUID.randomUUID(), source, null, actor);

    assertThat(staged.outcome()).isEqualTo(ReadingImport.Outcome.EXCEPTION);
    assertThat(staged.report())
        .containsExactly(
            new ReadingImport.RowReport(0, ReadingImport.Status.EXCEPTION, "DECIMAL_INVALID"),
            new ReadingImport.RowReport(1, ReadingImport.Status.EXCEPTION, "METER_UNKNOWN"),
            new ReadingImport.RowReport(2, ReadingImport.Status.VALID, null));
    verifyNoInteractions(readings, acceptances);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-04")
  void failedFreshSemanticValidationNeverAcceptsOrWritesACanonicalSubset() {
    var file = source("1");
    UUID id = UUID.randomUUID();
    var staged =
        new ReadingImport(
            id,
            null,
            source,
            file.sha256(),
            actor,
            AT,
            0,
            ReadingImport.Outcome.VALIDATED,
            null,
            null,
            List.of(new ReadingImport.RowReport(0, ReadingImport.Status.VALID, null)));
    when(imports.find(id)).thenReturn(Optional.of(staged));
    when(meters.lock(Set.of(meter))).thenReturn(Set.of(meter));
    when(snapshots.readFor(any()))
        .thenReturn(
            new ReadingBatchPolicy.Snapshot(
                Map.of(), List.of(), List.of(), Set.of(meter), Set.of(source), Map.of()));
    assertThatIllegalStateException().isThrownBy(() -> processor().accept(id, 0, actor));
    verifyNoInteractions(readings, acceptances);
    verify(writes, never()).markAccepted(any(), anyLong(), any(), any());
  }
}
