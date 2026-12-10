package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.metering.ManualReadingSourceValidation;
import vn.edu.hust.dmhust.modules.finance.application.metering.ReadingImportProcessor;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ImportAcceptanceWriteRepository;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.support.SharedPostgres;

class ReadingImportProcessorIT {
  private static final Instant AT = Instant.parse("2026-12-01T00:00:00Z");

  private record Fixture(
      JdbcTemplate jdbc,
      NamedParameterJdbcTemplate named,
      DataSourceTransactionManager manager,
      TransactionTemplate tx,
      UUID creator,
      UUID acceptor,
      UUID meter,
      EvidenceWriteRepositoryAdapter evidence,
      ImportReadRepositoryAdapter imports,
      ImportAcceptanceWriteRepositoryAdapter acceptances,
      ReadingImportProcessor processor) {}

  private Fixture fixture() throws Exception {
    var ds =
        new DriverManagerDataSource(
            FinanceSchemaFixtureSupport.database(),
            SharedPostgres.CONTAINER.getUsername(),
            SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var named = new NamedParameterJdbcTemplate(ds);
    var manager = new DataSourceTransactionManager(ds);
    var tx = new TransactionTemplate(manager);
    UUID creator = UUID.randomUUID(), acceptor = UUID.randomUUID(), meter = UUID.randomUUID();
    for (var actor : List.of(creator, acceptor))
      jdbc.update(
          "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic Finance','no-login',now(),now())",
          actor,
          actor + "@example.invalid");
    var h = new HousingFixtures(jdbc);
    var date = LocalDate.of(2026, 1, 1);
    var building = h.building(1);
    var type = h.roomType("Synthetic-" + creator, 1, 100, "ACTIVE", date);
    var room = h.room(building, "101", type, date);
    var evidence = new EvidenceWriteRepositoryAdapter(named);
    var json = JsonMapper.builder().build();
    var imports = new ImportReadRepositoryAdapter(named, json);
    var acceptances = new ImportAcceptanceWriteRepositoryAdapter(named);
    var processor = processor(manager, named, acceptances);
    UUID initial = UUID.randomUUID();
    tx.executeWithoutResult(s -> {
      evidence.store(
          FinanceEvidence.create(
              initial,
              FinanceEvidence.Kind.REPLACEMENT,
              "text/plain",
              "Synthetic installation record".getBytes(StandardCharsets.UTF_8),
              creator,
              AT));
      new MeterWriteRepositoryAdapter(named)
          .insert(Meter.create(meter, Meter.Utility.WATER, "m3", meter.toString(), null));
      new MeterAssignmentWriteRepositoryAdapter(named)
          .insert(
              UUID.randomUUID(),
              new MeterAssignmentPolicy.Assignment(
                  meter, room, Meter.Utility.WATER, AT.minusSeconds(1), null),
              initial,
              creator,
              AT);
    });
    return new Fixture(
        jdbc,
        named,
        manager,
        tx,
        creator,
        acceptor,
        meter,
        evidence,
        imports,
        acceptances,
        processor);
  }

  private ReadingImportProcessor processor(
      DataSourceTransactionManager manager,
      NamedParameterJdbcTemplate named,
      ImportAcceptanceWriteRepository acceptances) {
    var json = JsonMapper.builder().build();
    return new ReadingImportProcessor(
        manager,
        Clock.fixed(AT, ZoneOffset.UTC),
        new EvidenceReadRepositoryAdapter(named),
        new ImportReadRepositoryAdapter(named, json),
        new ReadingSnapshotReadRepositoryAdapter(named, json),
        new MeterWriteRepositoryAdapter(named),
        new ImportWriteRepositoryAdapter(named, json),
        new ReadingWriteRepositoryAdapter(named),
        acceptances,
        new ManualReadingSourceValidation(json));
  }

  private void parents(Fixture f) {
    f.jdbc.queryForList(
        "SELECT id FROM user_account WHERE id IN (?,?) ORDER BY id FOR KEY SHARE",
        f.creator,
        f.acceptor);
  }

  private ReadingImport stage(Fixture f, String... values) {
    UUID source = UUID.randomUUID();
    var text = new StringBuilder("meterId,observedAt,registerValue,unit,evidenceReference\n");
    for (var value : values)
      text.append(f.meter)
          .append(',')
          .append(AT)
          .append(',')
          .append(value)
          .append(",m3,")
          .append(source)
          .append('\n');
    var file =
        FinanceEvidence.create(
            source,
            FinanceEvidence.Kind.READING_SOURCE,
            "text/csv",
            text.toString().getBytes(StandardCharsets.UTF_8),
            f.creator,
            AT);
    return f.tx.execute(s -> {
      parents(f);
      f.evidence.store(file);
      return f.processor.stage(UUID.randomUUID(), source, null, f.creator);
    });
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-03")
  @Tag("AC-S2-F15-002-07")
  void freshDuplicatesKeepTheOriginalReportAndRecordActualCanonicalAttribution() throws Exception {
    var f = fixture();
    var first = stage(f, "1");
    var later = stage(f, "1", "1");
    assertThat(later.report())
        .extracting(ReadingImport.RowReport::status)
        .containsExactly(ReadingImport.Status.VALID, ReadingImport.Status.DUPLICATE);
    var original =
        f.tx.execute(s -> {
          parents(f);
          return f.processor.accept(first.id(), 0, f.acceptor);
        });
    var result =
        f.tx.execute(s -> {
          parents(f);
          return f.processor.accept(later.id(), 0, f.acceptor);
        });
    assertThat(result.rows())
        .allSatisfy(r -> {
          assertThat(r.canonicalReadingId())
              .isEqualTo(original.rows().getFirst().canonicalReadingId());
          assertThat(r.status()).isEqualTo(ReadingImport.Status.DUPLICATE);
        });
    var saved = f.imports.find(later.id()).orElseThrow();
    assertThat(saved.report()).isEqualTo(later.report());
    assertThat(saved.acceptedBy()).isEqualTo(f.acceptor);
    assertThat(saved.actor()).isEqualTo(f.creator);
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_reading", Integer.class))
        .isOne();
    assertThat(
            f.jdbc.queryForList(
                "SELECT status FROM finance_import_accepted_row WHERE import_id=? ORDER BY row_index",
                String.class,
                later.id()))
        .containsExactly("DUPLICATE", "DUPLICATE");
    assertThat(f.jdbc.queryForObject("SELECT import_id FROM finance_reading", UUID.class))
        .isEqualTo(first.id());
    assertThat(
            f.jdbc.queryForObject(
                """
                SELECT count(*) FROM finance_import_accepted_row a
                JOIN finance_reading r ON (r.id,r.current_revision)=(a.reading_id,a.reading_revision_id)
                """,
                Integer.class))
        .isEqualTo(3);
    assertThatThrownBy(() ->
            f.jdbc.update("DELETE FROM finance_import_accepted_row WHERE import_id=?", later.id()))
        .rootCause()
        .isInstanceOf(java.sql.SQLException.class)
        .extracting("SQLState")
        .isEqualTo("23514");
    assertThatIllegalStateException()
        .isThrownBy(() -> f.tx.execute(s -> f.processor.accept(later.id(), 0, f.acceptor)));
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-04")
  @Tag("AC-S2-F15-002-07")
  void invalidSourceAndLateMappingFailureLeaveNoAcceptedSubsetAndRerunSucceeds() throws Exception {
    var f = fixture();
    var invalid = stage(f, "1", "1e3");
    assertThat(invalid.outcome()).isEqualTo(ReadingImport.Outcome.EXCEPTION);
    assertThat(invalid.report()).hasSize(2);
    assertThatIllegalStateException()
        .isThrownBy(() -> f.tx.execute(s -> f.processor.accept(invalid.id(), 0, f.acceptor)));
    var valid = stage(f, "1");
    var failing =
        processor(
            f.manager,
            f.named,
            a -> {
              f.acceptances.store(a);
              throw new IllegalStateException("Injected late mapping failure");
            });
    assertThatIllegalStateException()
        .isThrownBy(() ->
            f.tx.execute(s -> {
              parents(f);
              return failing.accept(valid.id(), 0, f.acceptor);
            }));
    assertThat(f.imports.find(valid.id())).contains(valid);
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_reading", Integer.class))
        .isZero();
    assertThat(
            f.jdbc.queryForObject("SELECT count(*) FROM finance_reading_revision", Integer.class))
        .isZero();
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(*) FROM finance_import_accepted_row", Integer.class))
        .isZero();
    f.tx.executeWithoutResult(s -> {
      parents(f);
      f.processor.accept(valid.id(), 0, f.acceptor);
    });
    var conflict = stage(f, "2");
    assertThat(conflict.outcome()).isEqualTo(ReadingImport.Outcome.EXCEPTION);
    assertThat(conflict.report())
        .singleElement()
        .satisfies(r -> assertThat(r.reason()).contains("READING_CONFLICT"));
    assertThat(
            f.jdbc.queryForObject(
                "SELECT register_value FROM finance_reading", java.math.BigDecimal.class))
        .isEqualByComparingTo("1");
    assertThat(f.imports.find(invalid.id())).contains(invalid);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-03")
  void concurrentDifferentImportsShareOneCanonicalObservationAndRetainBothAcceptances()
      throws Exception {
    var f = fixture();
    var first = stage(f, "1");
    var second = stage(f, "1");
    var ready = new CountDownLatch(2);
    var go = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      var futures = new ArrayList<Future<ReadingImportAcceptance>>();
      for (var staged : List.of(first, second))
        futures.add(
            pool.submit(() ->
                f.tx.execute(s -> {
                  parents(f);
                  ready.countDown();
                  try {
                    if (!go.await(10, TimeUnit.SECONDS))
                      throw new IllegalStateException("Test start timed out");
                  } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(interrupted);
                  }
                  return f.processor.accept(staged.id(), 0, f.acceptor);
                })));
      try {
        assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
        go.countDown();
        var a = futures.getFirst().get(15, TimeUnit.SECONDS).rows().getFirst();
        var b = futures.getLast().get(15, TimeUnit.SECONDS).rows().getFirst();
        assertThat(a.canonicalReadingId()).isEqualTo(b.canonicalReadingId());
        assertThat(List.of(a.status(), b.status()))
            .containsExactlyInAnyOrder(ReadingImport.Status.VALID, ReadingImport.Status.DUPLICATE);
      } finally {
        go.countDown();
      }
    }
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_reading", Integer.class))
        .isOne();
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(*) FROM finance_import WHERE outcome='ACCEPTED'", Integer.class))
        .isEqualTo(2);
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(*) FROM finance_import_accepted_row", Integer.class))
        .isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void refusesMissingOrReadOnlyCallerTransactionBeforeProcessingSource() throws Exception {
    var f = fixture();
    var staged = stage(f, "1");
    assertThatThrownBy(() -> f.processor.accept(staged.id(), 0, f.acceptor))
        .isInstanceOf(IllegalTransactionStateException.class);
    var readOnly = new TransactionTemplate(f.manager);
    readOnly.setReadOnly(true);
    assertThatIllegalStateException()
        .isThrownBy(() -> readOnly.execute(s -> f.processor.accept(staged.id(), 0, f.acceptor)));
    assertThat(f.imports.find(staged.id())).contains(staged);
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_reading", Integer.class))
        .isZero();
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-03")
  @Tag("AC-S2-F15-002-07")
  void manualJsonRequiresTheCompleteSourceAndAcceptsFiveHundredRowsAtomically() throws Exception {
    var f = fixture();
    UUID source = UUID.randomUUID();
    String row =
        """
        {"meterId":"%s","observedAt":"%s","registerValue":"1.000","unit":"m3","evidenceReference":"%s"}
        """
            .formatted(f.meter, AT, source);
    var file =
        FinanceEvidence.create(
            source,
            FinanceEvidence.Kind.READING_SOURCE,
            "application/json",
            ("[" + String.join(",", Collections.nCopies(500, row)) + "]")
                .getBytes(StandardCharsets.UTF_8),
            f.creator,
            AT);
    var typed =
        new ReadingBatchPolicy.SourceRow(
            new MeterReadingPolicy.Reading(f.meter, AT, java.math.BigDecimal.ONE, "m3"), source);
    f.tx.executeWithoutResult(s -> {
      parents(f);
      f.evidence.store(file);
    });
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            f.tx.execute(s -> {
              parents(f);
              return f.processor.stageManual(
                  UUID.randomUUID(), source, null, f.creator, Collections.nCopies(499, typed));
            }));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            f.tx.execute(s -> {
              parents(f);
              return f.processor.stage(UUID.randomUUID(), source, null, f.creator);
            }));
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_import", Integer.class))
        .isZero();
    var csv = stage(f, "1");
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            f.tx.execute(s -> {
              parents(f);
              return f.processor.stageManual(
                  UUID.randomUUID(), csv.sourceReference(), null, f.creator, List.of(typed));
            }));
    var staged =
        f.tx.execute(s -> {
          parents(f);
          return f.processor.stageManual(
              UUID.randomUUID(), source, null, f.creator, Collections.nCopies(500, typed));
        });
    assertThat(staged.report()).hasSize(500);
    assertThat(staged.outcome()).isEqualTo(ReadingImport.Outcome.VALIDATED);
    var accepted =
        f.tx.execute(s -> {
          parents(f);
          return f.processor.accept(staged.id(), 0, f.acceptor);
        });
    assertThat(accepted.rows()).hasSize(500);
    assertThat(accepted.rows())
        .extracting(ReadingImportAcceptance.Row::canonicalReadingId)
        .containsOnly(accepted.rows().getFirst().canonicalReadingId());
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_reading", Integer.class))
        .isOne();
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(*) FROM finance_import_accepted_row WHERE import_id=?",
                Integer.class,
                staged.id()))
        .isEqualTo(500);
    assertThat(f.imports.find(staged.id()).orElseThrow().acceptedBy()).isEqualTo(f.acceptor);
  }
}
