package vn.edu.hust.dmhust.modules.finance.application.metering;

import java.io.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.*;
import java.util.stream.Collectors;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.*;
import vn.edu.hust.dmhust.modules.finance.application.audit.FinanceAudit;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;

/** C-internal reading source unit of work after fresh authorization and early request claim. */
public final class ReadingImportProcessor {
  private final TransactionTemplate transaction;
  private final Clock clock;
  private final EvidenceReadRepository evidence;
  private final ImportReadRepository imports;
  private final ReadingSnapshotReadRepository snapshots;
  private final ManualReadingSourceValidation manual;
  private final Function<Set<UUID>, Set<UUID>> lockMeters;
  private final Consumer<ReadingImport> insertImport;
  private final ToLongFunction<ReadingImport> acceptImport;
  private final Function<List<ReadingWriteRepository.AcceptedReading>, List<UUID>> insertReadings;
  private final Consumer<ReadingImportAcceptance> storeAcceptance;
  private final Consumer<AuditEntry> audit;

  public ReadingImportProcessor(
      PlatformTransactionManager manager,
      Clock clock,
      EvidenceReadRepository evidence,
      ImportReadRepository imports,
      ReadingSnapshotReadRepository snapshots,
      MeterWriteRepository meters,
      ImportWriteRepository writes,
      ReadingWriteRepository readings,
      ImportAcceptanceWriteRepository acceptances,
      ManualReadingSourceValidation manual,
      Consumer<AuditEntry> audit) {
    transaction = new TransactionTemplate(manager);
    transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_MANDATORY);
    this.clock = Objects.requireNonNull(clock);
    this.evidence = evidence;
    this.imports = imports;
    this.snapshots = snapshots;
    this.manual = Objects.requireNonNull(manual);
    // Retain only the specific command capabilities this internal processor uses.
    lockMeters = meters::lock;
    insertImport = writes::insert;
    acceptImport =
        accepted ->
            writes.markAccepted(
                accepted.id(),
                accepted.revision() - 1,
                accepted.acceptedBy(),
                accepted.acceptedAt());
    insertReadings = readings::insertAll;
    storeAcceptance = acceptances::store;
    this.audit = Objects.requireNonNull(audit);
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public ReadingImport stage(UUID id, UUID source, UUID parent, UUID actor) {
    return stageSource(id, source, parent, actor, null);
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public ReadingImport stageManual(
      UUID id, UUID source, UUID parent, UUID actor, List<ReadingBatchPolicy.SourceRow> submitted) {
    return stageSource(id, source, parent, actor, List.copyOf(submitted));
  }

  private ReadingImport stageSource(
      UUID id, UUID source, UUID parent, UUID actor, List<ReadingBatchPolicy.SourceRow> submitted) {
    Objects.requireNonNull(id);
    Objects.requireNonNull(actor);
    return transaction.execute(status -> {
      requireCommandTransaction();
      var file = source(source);
      if ((submitted != null) != file.mediaType().equals("application/json"))
        throw new IllegalArgumentException(
            "Manual rows require their complete retained JSON source");
      var parsed = submitted == null ? parse(file) : manual.validateMatching(file, submitted);
      if (parsed.report().isEmpty())
        throw new IllegalArgumentException("No reportable source rows");
      var report = parsed.report();
      boolean ready = parsed.ready();
      if (ready) {
        var semantic = validate(sourceRows(parsed));
        report = semantic.report();
        ready = semantic.ready();
      } else if (!parsed.diagnosticRows().isEmpty()) {
        report = withSourceProblems(parsed);
      }
      var staged =
          new ReadingImport(
              id,
              parent,
              source,
              file.sha256(),
              actor,
              now(),
              0,
              ready ? ReadingImport.Outcome.VALIDATED : ReadingImport.Outcome.EXCEPTION,
              null,
              null,
              report);
      insertImport.accept(staged);
      return staged;
    });
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-03 AC-S2-F15-002-04 AC-S2-F15-002-07
  // TRACE: US-S2-F15-010 AC-S2-F15-010-01
  public ReadingImportAcceptance accept(UUID id, long expectedRevision, UUID actor) {
    Objects.requireNonNull(actor);
    if (expectedRevision < 0)
      throw new IllegalArgumentException("Invalid expected import revision");
    return transaction.execute(status -> {
      requireCommandTransaction();
      var original = unaccepted(id, expectedRevision);
      var file = source(original.sourceReference());
      if (!file.sha256().equals(original.sourceDigest()))
        throw new IllegalStateException("Source digest changed");
      var parsed = parse(file);
      if (!parsed.ready() || parsed.report().size() != original.report().size())
        throw new IllegalStateException("Retained source is unresolved or inconsistent");
      var rows = sourceRows(parsed);
      var checked = validate(rows);
      // A competing acceptance can finish while this command waits on the shared meter guards.
      var current = unaccepted(id, expectedRevision);
      if (!current.equals(original)) throw new IllegalStateException("Staged source changed");
      if (!checked.ready())
        throw new IllegalStateException("Whole source requires fresh exception resolution");
      Instant acceptedAt = now();
      var accepted = current.accept(expectedRevision, actor, acceptedAt);
      var ids =
          insertReadings.apply(
              rows.stream()
                  .map(r ->
                      new ReadingWriteRepository.AcceptedReading(
                          r.reading(), r.evidenceReference(), actor, acceptedAt, id))
                  .toList());
      if (ids.size() != rows.size())
        throw new IllegalStateException("Incomplete canonical source mapping");
      var mapping = new ArrayList<ReadingImportAcceptance.Row>();
      for (int i = 0; i < rows.size(); i++)
        mapping.add(
            new ReadingImportAcceptance.Row(i, ids.get(i), checked.report().get(i).status()));
      var result = new ReadingImportAcceptance(id, mapping);
      if (acceptImport.applyAsLong(accepted) != accepted.revision())
        throw new IllegalStateException("Unexpected accepted revision");
      storeAcceptance.accept(result);
      var observed = rows.stream().map(r -> r.reading().observedAt()).sorted().toList();
      audit.accept(
          FinanceAudit.byFinanceStaff(
              actor,
              FinanceAudit.READING_IMPORT_ACCEPTED,
              FinanceAudit.TARGET_READING_IMPORT,
              id,
              Map.of(),
              FinanceAudit.values(
                  "sourceEvidenceId", current.sourceReference(),
                  "importRevision", accepted.revision(),
                  "readingCount", ids.size(),
                  "readingRevisions", ids,
                  "periodFrom", observed.getFirst(),
                  "periodTo", observed.getLast()),
              null,
              observed.getFirst()));
      return result;
    });
  }

  private ReadingImport unaccepted(UUID id, long revision) {
    var saved =
        imports
            .find(Objects.requireNonNull(id))
            .orElseThrow(() -> new NoSuchElementException("Import not found"));
    if (saved.revision() != revision || saved.outcome() != ReadingImport.Outcome.VALIDATED)
      throw new IllegalStateException("Import is stale, already accepted or unresolved");
    return saved;
  }

  private ReadingBatchPolicy.Result validate(List<ReadingBatchPolicy.SourceRow> rows) {
    var requested = rows.stream().map(r -> r.reading().meterId()).collect(Collectors.toSet());
    var guarded = lockMeters.apply(requested);
    var snapshot = snapshots.readFor(rows);
    if (!guarded.containsAll(snapshot.meters().keySet()))
      throw new IllegalStateException("Meter source set changed; retry the whole command");
    return new ReadingBatchPolicy(clock).validate(rows, snapshot);
  }

  private FinanceEvidence source(UUID id) {
    var row =
        evidence
            .find(Objects.requireNonNull(id))
            .orElseThrow(() -> new NoSuchElementException("Source not found"));
    if (!row.id().equals(id)
        || row.kind() != FinanceEvidence.Kind.READING_SOURCE
        || !Set.of("text/csv", "text/plain", "application/json").contains(row.mediaType()))
      throw new IllegalArgumentException("A complete retained reading source is required");
    var bytes =
        evidence
            .content(id)
            .orElseThrow(() -> new IllegalStateException("Source content unavailable"));
    var file =
        FinanceEvidence.create(
            row.id(), row.kind(), row.mediaType(), bytes, row.actorId(), row.createdAt());
    if (file.sizeBytes() != row.sizeBytes() || !file.sha256().equals(row.sha256()))
      throw new IllegalStateException("Source integrity check failed");
    return file;
  }

  private ReadingImportValidation.Result parse(FinanceEvidence file) {
    if (file.mediaType().equals("application/json")) {
      var parsed = manual.validate(file);
      if (parsed.report().isEmpty())
        throw new IllegalArgumentException("No reportable source rows");
      return parsed;
    }
    try {
      var parsed = new ReadingImportValidation().validate(new ByteArrayInputStream(file.content()));
      if (parsed.report().isEmpty())
        throw new IllegalArgumentException("No reportable source rows");
      return parsed;
    } catch (IOException invalid) {
      throw new UncheckedIOException(invalid);
    }
  }

  /**
   * The report of a file with malformed rows: its well-formed rows are checked against Finance too,
   * so that one malformed row does not make an unknown meter or a future reading look valid. The
   * file stays an exception.
   */
  private List<ReadingImport.RowReport> withSourceProblems(ReadingImportValidation.Result parsed) {
    var report = new ArrayList<>(parsed.report());
    var checked = validate(sourceRows(parsed.diagnosticRows())).report();
    for (int i = 0; i < checked.size(); i++) {
      int row = parsed.diagnosticRows().get(i).index();
      if (report.get(row).status() != ReadingImport.Status.EXCEPTION)
        report.set(
            row,
            new ReadingImport.RowReport(row, checked.get(i).status(), checked.get(i).reason()));
    }
    return report;
  }

  private List<ReadingBatchPolicy.SourceRow> sourceRows(ReadingImportValidation.Result parsed) {
    return sourceRows(parsed.sourceRows());
  }

  private List<ReadingBatchPolicy.SourceRow> sourceRows(List<MeterReadingCsvParser.Row> rows) {
    return rows.stream()
        .map(r ->
            new ReadingBatchPolicy.SourceRow(
                new MeterReadingPolicy.Reading(r.meterId(), r.observedAt(), r.value(), r.unit()),
                r.evidenceReference()))
        .toList();
  }

  private Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }

  private void requireCommandTransaction() {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException(
          "Import processing requires an authorized caller's write transaction");
  }
}
