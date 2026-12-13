package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.metering.ReadingImportValidation;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReadingWriteRepository.AcceptedReading;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;
import vn.edu.hust.dmhust.support.SharedPostgres;

class ImportRepositoryIT {
  private static final Instant AT = Instant.parse("2026-12-01T00:00:00Z");

  private record Fixture(
      String url,
      JdbcTemplate jdbc,
      TransactionTemplate tx,
      UUID creator,
      UUID acceptor,
      UUID meter,
      ImportWriteRepositoryAdapter write,
      ImportReadRepositoryAdapter read,
      ReadingWriteRepositoryAdapter readings,
      EvidenceWriteRepositoryAdapter evidence) {}

  private Fixture fixture(boolean current) throws Exception {
    String url;
    if (current) url = FinanceSchemaFixtureSupport.database();
    else {
      url = SharedPostgres.freshDatabase();
      FinanceSchemaFixtureSupport.migrate(url, "db/changelog/db.changelog-master.xml");
      for (String file : FinanceSchemaFixtureSupport.FILES) {
        if (file.equals("012-finance-import-history.xml")) break;
        FinanceSchemaFixtureSupport.migrate(url, "db/changelog/finance/" + file);
      }
    }
    var ds =
        new DriverManagerDataSource(
            url, SharedPostgres.CONTAINER.getUsername(), SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var named = new NamedParameterJdbcTemplate(ds);
    var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    UUID creator = UUID.randomUUID(), acceptor = UUID.randomUUID(), meter = UUID.randomUUID();
    for (var actor : List.of(creator, acceptor))
      jdbc.update(
          "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic Finance','synthetic',now(),now())",
          actor,
          actor + "@example.invalid");
    tx.executeWithoutResult(s ->
        new MeterWriteRepositoryAdapter(named)
            .insert(Meter.create(meter, Meter.Utility.WATER, "m3", "Synthetic-" + meter, null)));
    var json = JsonMapper.builder().build();
    return new Fixture(
        url,
        jdbc,
        tx,
        creator,
        acceptor,
        meter,
        new ImportWriteRepositoryAdapter(named, json),
        new ImportReadRepositoryAdapter(named, json),
        new ReadingWriteRepositoryAdapter(named),
        new EvidenceWriteRepositoryAdapter(named));
  }

  private void parents(Fixture f) {
    f.jdbc.queryForList(
        "SELECT id FROM user_account WHERE id IN (?,?) ORDER BY id FOR KEY SHARE",
        f.creator,
        f.acceptor);
  }

  private ReadingImport source(Fixture f, UUID parent, boolean invalid) throws Exception {
    UUID evidence = UUID.randomUUID();
    String row = f.meter + ",2026-12-01T00:00:00Z,%s,m3," + evidence + "\n";
    byte[] bytes =
        ("meterId,observedAt,registerValue,unit,evidenceReference\n"
                + row.formatted("1")
                + (invalid ? row.formatted("1e3") : ""))
            .getBytes(StandardCharsets.UTF_8);
    var file =
        FinanceEvidence.create(
            evidence, FinanceEvidence.Kind.READING_SOURCE, "text/csv", bytes, f.creator, AT);
    f.tx.executeWithoutResult(s -> {
      parents(f);
      f.evidence.store(file);
    });
    var report = new ReadingImportValidation().validate(new ByteArrayInputStream(bytes));
    return new ReadingImport(
        UUID.randomUUID(),
        parent,
        evidence,
        file.sha256(),
        f.creator,
        AT,
        0,
        invalid ? ReadingImport.Outcome.EXCEPTION : ReadingImport.Outcome.VALIDATED,
        null,
        null,
        report.report());
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void invalidImportRemainsImmutableAndCorrectedResubmissionKeepsItsParent() throws Exception {
    var f = fixture(true);
    var original = source(f, null, true);
    f.tx.executeWithoutResult(s -> {
      parents(f);
      f.write.insert(original);
    });
    assertThat(f.read.find(original.id())).contains(original);
    assertThatIllegalStateException()
        .isThrownBy(
            () -> f.tx.execute(s -> f.write.markAccepted(original.id(), 0, f.acceptor, AT)));
    assertThatThrownBy(() ->
            f.jdbc.update("UPDATE finance_import SET row_report='[]' WHERE id=?", original.id()))
        .rootCause()
        .isInstanceOf(java.sql.SQLException.class)
        .extracting("SQLState")
        .isEqualTo("23514");
    var unchanged =
        new ReadingImport(
            UUID.randomUUID(),
            original.id(),
            original.sourceReference(),
            original.sourceDigest(),
            f.creator,
            AT,
            0,
            original.outcome(),
            null,
            null,
            original.report());
    assertThatIllegalArgumentException()
        .isThrownBy(() -> f.tx.executeWithoutResult(s -> f.write.insert(unchanged)));
    var revised = source(f, original.id(), false);
    f.tx.executeWithoutResult(s -> {
      parents(f);
      f.write.insert(revised);
    });
    assertThat(f.read.find(revised.id()).orElseThrow().parentImportId()).isEqualTo(original.id());
    assertThat(f.read.find(original.id())).contains(original);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-03")
  @Tag("AC-S2-F15-002-07")
  void canonicalRowsAndAcceptanceRollBackTogetherAndPreserveAcceptor() throws Exception {
    var f = fixture(true);
    var staged = source(f, null, false);
    f.tx.executeWithoutResult(s -> {
      parents(f);
      f.write.insert(staged);
    });
    var reading =
        new AcceptedReading(
            new MeterReadingPolicy.Reading(f.meter, AT, java.math.BigDecimal.ONE, "m3"),
            staged.sourceReference(),
            f.acceptor,
            AT.plusSeconds(1),
            staged.id());
    assertThatThrownBy(() ->
            f.tx.executeWithoutResult(s -> {
              parents(f);
              f.readings.insertAll(List.of(reading));
              f.write.markAccepted(staged.id(), 0, f.acceptor, AT.plusSeconds(1));
              throw new IllegalStateException("Injected rollback");
            }))
        .isInstanceOf(IllegalStateException.class);
    assertThat(f.read.find(staged.id())).contains(staged);
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_reading", Integer.class))
        .isZero();
    assertThat(
            f.jdbc.queryForObject("SELECT count(*) FROM finance_reading_revision", Integer.class))
        .isZero();
    f.tx.executeWithoutResult(s -> {
      parents(f);
      f.readings.insertAll(List.of(reading));
      assertThat(f.write.markAccepted(staged.id(), 0, f.acceptor, AT.plusSeconds(1))).isOne();
    });
    var accepted = f.read.find(staged.id()).orElseThrow();
    assertThat(accepted.acceptedBy()).isEqualTo(f.acceptor);
    assertThat(accepted.actor()).isEqualTo(f.creator);
    assertThat(accepted.report()).isEqualTo(staged.report());
    assertThat(f.jdbc.queryForObject("SELECT import_id FROM finance_reading", UUID.class))
        .isEqualTo(staged.id());
    assertThatIllegalStateException()
        .isThrownBy(() ->
            f.tx.execute(s -> f.write.markAccepted(staged.id(), 0, f.creator, AT.plusSeconds(2))));
    assertThatThrownBy(() ->
            f.jdbc.update(
                "UPDATE finance_import SET accepted_by=? WHERE id=?", f.creator, staged.id()))
        .rootCause()
        .isInstanceOf(java.sql.SQLException.class)
        .extracting("SQLState")
        .isEqualTo("23514");
    assertThatThrownBy(() -> f.jdbc.update("DELETE FROM finance_import WHERE id=?", staged.id()))
        .rootCause()
        .isInstanceOf(java.sql.SQLException.class)
        .extracting("SQLState")
        .isEqualTo("23514");
  }

  @Test
  @Tag("AC-S2-F15-002-07")
  void upgradeRetainsLegacyAcceptanceWithoutInventingAnAcceptor() throws Exception {
    var f = fixture(false);
    var staged = source(f, null, false);
    f.tx.executeWithoutResult(s -> {
      parents(f);
      f.write.insert(staged);
    });
    f.jdbc.update(
        "UPDATE finance_import SET outcome='ACCEPTED',revision=1,accepted_at=? WHERE id=?",
        java.sql.Timestamp.from(AT.plusSeconds(1)),
        staged.id());
    FinanceSchemaFixtureSupport.migrate(
        f.url, "db/changelog/finance/012-finance-import-history.xml");
    var legacy = f.read.find(staged.id()).orElseThrow();
    assertThat(legacy.outcome()).isEqualTo(ReadingImport.Outcome.ACCEPTED);
    assertThat(legacy.acceptedBy()).isNull();
    assertThat(legacy.acceptedAt()).isEqualTo(AT.plusSeconds(1));
    assertThat(legacy.actor()).isEqualTo(f.creator);
  }
}
