package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * Database-level evidence for the metering and tariff schema (S2-F15 T009–T016, T154) that the
 * repository and HTTP suites exercise only through their adapters: append-only assignment and
 * tariff history, current-revision ownership at commit, first-of-month schedules, closed tariff
 * actions, one observation per meter instant, the import state machine and its retained accepted
 * rows. Real PostgreSQL migrated by the production master; no Spring context.
 */
class MeteringScheduleConstraintIT {
  private static final String CHECK = "23514", FOREIGN_KEY = "23503", UNIQUE = "23505";

  private record Fixture(String url, UUID actor, UUID evidence, UUID meter, UUID room) {}

  private Fixture fixture() throws Exception {
    String url = FinanceSchemaFixtureSupport.database();
    UUID actor = UUID.randomUUID(), evidence = UUID.randomUUID(), meter = UUID.randomUUID();
    var housing =
        new HousingFixtures(
            new JdbcTemplate(
                new DriverManagerDataSource(
                    url,
                    SharedPostgres.CONTAINER.getUsername(),
                    SharedPostgres.CONTAINER.getPassword())));
    var since = LocalDate.of(2026, 1, 1);
    var type = housing.roomType("Synthetic-" + UUID.randomUUID(), 2, 100, "ACTIVE", since);
    UUID room = housing.room(housing.building(1), "1", type, since);
    try (Connection c = FinanceSchemaFixtureSupport.connect(url);
        var s = c.createStatement()) {
      s.executeUpdate(
          "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES ('"
              + actor
              + "','"
              + actor
              + "@example.invalid','STAFF','Synthetic Finance','no-login',now(),now())");
      s.executeUpdate(
          "INSERT INTO finance_evidence(id,kind,content,sha256,size_bytes,media_type,actor_id,created_at,retention_held) VALUES ('"
              + evidence
              + "','READING_SOURCE',decode('01','hex'),'"
              + "0".repeat(64)
              + "',1,'text/csv','"
              + actor
              + "',now(),false)");
      s.executeUpdate(
          "INSERT INTO finance_meter(id,utility,unit,register_identity,normalized_identity,revision) VALUES ('"
              + meter
              + "','ELECTRICITY','kWh','M-"
              + meter
              + "','m-"
              + meter
              + "',0)");
    }
    return new Fixture(url, actor, evidence, meter, room);
  }

  private static void rejected(Statement s, String sql, String state) {
    assertThatThrownBy(() -> s.executeUpdate(sql))
        .as(sql)
        .isInstanceOf(SQLException.class)
        .extracting("SQLState")
        .isEqualTo(state);
  }

  private static void commitRejected(Connection c, String state) throws SQLException {
    assertThatThrownBy(c::commit)
        .isInstanceOf(SQLException.class)
        .extracting("SQLState")
        .isEqualTo(state);
    c.rollback();
  }

  private static String assignment(
      Fixture f, UUID id, UUID current, String from, String to, String utility) {
    return "INSERT INTO finance_meter_assignment(id,meter_id,room_id,utility,effective_from,effective_to,evidence_reference,current_revision) VALUES ('"
        + id
        + "','"
        + f.meter
        + "','"
        + f.room
        + "','"
        + utility
        + "','"
        + from
        + "',"
        + (to == null ? "NULL" : "'" + to + "'")
        + ",'"
        + f.evidence
        + "','"
        + current
        + "')";
  }

  private static String assignmentRevision(
      Fixture f, UUID id, UUID owner, long revision, String from, String to, String utility) {
    return "INSERT INTO finance_meter_assignment_revision(id,assignment_id,revision,effective_from,effective_to,meter_id,room_id,utility,evidence_reference,recorded_at,actor_id) VALUES ('"
        + id
        + "','"
        + owner
        + "',"
        + revision
        + ",'"
        + from
        + "',"
        + (to == null ? "NULL" : "'" + to + "'")
        + ",'"
        + f.meter
        + "','"
        + f.room
        + "','"
        + utility
        + "','"
        + f.evidence
        + "',now(),'"
        + f.actor
        + "')";
  }

  /** Commits one open assignment with its first revision and returns the assignment ID. */
  private static UUID committedAssignment(Connection c, Fixture f, UUID revision)
      throws SQLException {
    UUID id = UUID.randomUUID();
    c.setAutoCommit(false);
    try (var s = c.createStatement()) {
      s.executeUpdate(assignment(f, id, revision, "2026-01-01T00:00Z", null, "ELECTRICITY"));
      s.executeUpdate(
          assignmentRevision(f, revision, id, 1, "2026-01-01T00:00Z", null, "ELECTRICITY"));
    }
    c.commit();
    c.setAutoCommit(true);
    return id;
  }

  private static String tariff(
      UUID id, UUID assignment, String month, String price, UUID current, UUID actor) {
    return "INSERT INTO finance_tariff(id,assignment_scope,utility,effective_month,unit_price,current_revision,actor,recorded_at) VALUES ('"
        + id
        + "','"
        + assignment
        + "','ELECTRICITY','"
        + month
        + "',"
        + price
        + ",'"
        + current
        + "','"
        + actor
        + "',now())";
  }

  private static String tariffRevision(
      UUID id,
      UUID tariff,
      long revision,
      String action,
      String month,
      String price,
      UUID correction,
      String reason,
      UUID actor) {
    return "INSERT INTO finance_tariff_revision(id,tariff_id,revision,action,unit_price,effective_month,source_correction_id,reason,recorded_at,actor_id) VALUES ('"
        + id
        + "','"
        + tariff
        + "',"
        + revision
        + ",'"
        + action
        + "',"
        + price
        + ",'"
        + month
        + "',"
        + (correction == null ? "NULL" : "'" + correction + "'")
        + ","
        + (reason == null ? "NULL" : "'" + reason + "'")
        + ",now(),'"
        + actor
        + "')";
  }

  private static String reading(
      Fixture f, UUID id, UUID current, String observed, String value, String unit, long source) {
    return "INSERT INTO finance_reading(id,meter_id,observed_at,current_revision,accepted_at,unit,register_value,source_revision) VALUES ('"
        + id
        + "','"
        + f.meter
        + "','"
        + observed
        + "','"
        + current
        + "',now(),'"
        + unit
        + "',"
        + value
        + ","
        + source
        + ")";
  }

  private static String readingRevision(Fixture f, UUID id, UUID owner, String observed) {
    return "INSERT INTO finance_reading_revision(id,reading_id,revision,register_value,observed_at,evidence_reference,recorded_at,actor_id) VALUES ('"
        + id
        + "','"
        + owner
        + "',1,10,'"
        + observed
        + "','"
        + f.evidence
        + "',now(),'"
        + f.actor
        + "')";
  }

  private static String importRow(
      Fixture f, UUID id, String outcome, String acceptedAt, UUID parent, String digest) {
    return "INSERT INTO finance_import(id,source_digest,source_reference,actor,outcome,revision,recorded_at,row_report,parent_import_id,accepted_at) VALUES ('"
        + id
        + "','"
        + digest
        + "','"
        + f.evidence
        + "','"
        + f.actor
        + "','"
        + outcome
        + "',0,'2026-02-01T00:00Z','[]'::jsonb,"
        + (parent == null ? "NULL" : "'" + parent + "'")
        + ","
        + (acceptedAt == null ? "NULL" : "'" + acceptedAt + "'")
        + ")";
  }

  private static String scalar(Connection c, String sql) throws SQLException {
    try (var s = c.createStatement();
        var r = s.executeQuery(sql)) {
      assertThat(r.next()).as(sql).isTrue();
      return r.getString(1);
    }
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  void assignmentHistoryIsAppendOnlyAndCurrentRevisionMustBelongToItsAssignment() throws Exception {
    var f = fixture();
    try (Connection c = FinanceSchemaFixtureSupport.connect(f.url)) {
      UUID revision = UUID.randomUUID();
      UUID original = committedAssignment(c, f, revision);

      c.setAutoCommit(false);
      try (var s = c.createStatement()) {
        s.executeUpdate(
            assignment(f, UUID.randomUUID(), revision, "2026-03-01T00:00Z", null, "ELECTRICITY"));
      }
      commitRejected(c, FOREIGN_KEY);
      try (var s = c.createStatement()) {
        s.executeUpdate(
            assignment(
                f, UUID.randomUUID(), UUID.randomUUID(), "2026-03-01T00:00Z", null, "ELECTRICITY"));
      }
      commitRejected(c, FOREIGN_KEY);
      c.setAutoCommit(true);

      try (var s = c.createStatement()) {
        rejected(
            s,
            assignment(
                f,
                UUID.randomUUID(),
                UUID.randomUUID(),
                "2026-03-01T00:00Z",
                "2026-03-01T00:00Z",
                "ELECTRICITY"),
            CHECK);
        rejected(
            s,
            assignmentRevision(
                f,
                UUID.randomUUID(),
                original,
                2,
                "2026-03-01T00:00Z",
                "2026-02-01T00:00Z",
                "ELECTRICITY"),
            CHECK);
        rejected(
            s,
            assignmentRevision(
                f, UUID.randomUUID(), original, 0, "2026-03-01T00:00Z", null, "ELECTRICITY"),
            CHECK);
        rejected(
            s,
            assignmentRevision(
                f, UUID.randomUUID(), original, 1, "2026-03-01T00:00Z", null, "ELECTRICITY"),
            UNIQUE);
        rejected(
            s,
            assignmentRevision(
                f, UUID.randomUUID(), original, 2, "2026-03-01T00:00Z", null, "WATER"),
            FOREIGN_KEY);
        rejected(
            s,
            "UPDATE finance_meter_assignment_revision SET effective_to='2026-02-01T00:00Z' WHERE id='"
                + revision
                + "'",
            CHECK);
        rejected(
            s, "DELETE FROM finance_meter_assignment_revision WHERE id='" + revision + "'", CHECK);
      }
      assertThat(
              scalar(
                  c,
                  "SELECT count(*)::text || '|' || coalesce(max(effective_to)::text,'open') FROM finance_meter_assignment_revision WHERE assignment_id='"
                      + original
                      + "'"))
          .isEqualTo("1|open");
      assertThat(scalar(c, "SELECT count(*)::text FROM finance_meter_assignment")).isEqualTo("1");
    }
  }

  @Test
  @Tag("AC-S2-F15-002-03")
  @Tag("AC-S2-F15-002-04")
  void oneObservationPerMeterInstantKeepsTheAcceptedValueAndTheMeterUnit() throws Exception {
    var f = fixture();
    UUID accepted = UUID.randomUUID(), revision = UUID.randomUUID();
    try (Connection c = FinanceSchemaFixtureSupport.connect(f.url)) {
      c.setAutoCommit(false);
      try (var s = c.createStatement()) {
        s.executeUpdate(reading(f, accepted, revision, "2026-01-31T17:00:00Z", "10", "kWh", 1));
        s.executeUpdate(readingRevision(f, revision, accepted, "2026-01-31T17:00:00Z"));
      }
      c.commit();
      c.setAutoCommit(true);
      try (var s = c.createStatement()) {
        rejected(
            s,
            reading(
                f, UUID.randomUUID(), UUID.randomUUID(), "2026-01-31T17:00:00Z", "11", "kWh", 1),
            UNIQUE);
        rejected(
            s,
            reading(f, UUID.randomUUID(), UUID.randomUUID(), "2026-02-28T17:00:00Z", "11", "m3", 1),
            FOREIGN_KEY);
        rejected(
            s,
            reading(
                f, UUID.randomUUID(), UUID.randomUUID(), "2026-02-28T17:00:00Z", "-1", "kWh", 1),
            CHECK);
        rejected(
            s,
            reading(
                f, UUID.randomUUID(), UUID.randomUUID(), "2026-02-28T17:00:00Z", "11", "kWh", 0),
            CHECK);
      }
      assertThat(
              scalar(
                  c,
                  "SELECT count(*)::text || '|' || min(register_value)::text FROM finance_reading WHERE meter_id='"
                      + f.meter
                      + "'"))
          .isEqualTo("1|10.000000");
    }
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  @Tag("AC-S2-F15-003-02")
  void tariffScheduleStartsOnAMonthAndKeepsAClosedAppendOnlyActionHistory() throws Exception {
    var f = fixture();
    try (Connection c = FinanceSchemaFixtureSupport.connect(f.url)) {
      UUID assignment = committedAssignment(c, f, UUID.randomUUID());
      UUID tariff = UUID.randomUUID(), created = UUID.randomUUID();
      c.setAutoCommit(false);
      try (var s = c.createStatement()) {
        s.executeUpdate(tariff(tariff, assignment, "2026-02-01", "1500", created, f.actor));
        s.executeUpdate(
            tariffRevision(
                created, tariff, 1, "CREATED", "2026-02-01", "1500", null, null, f.actor));
      }
      c.commit();

      try (var s = c.createStatement()) {
        s.executeUpdate(
            tariff(UUID.randomUUID(), assignment, "2026-03-01", "1600", created, f.actor));
      }
      commitRejected(c, FOREIGN_KEY);
      c.setAutoCommit(true);

      UUID origin = UUID.randomUUID();
      try (var s = c.createStatement()) {
        s.executeUpdate(
            "INSERT INTO finance_source_correction(id,source_kind,source_id,previous_revision,corrected_revision,evidence_reference,reason,actor_id,recorded_at) VALUES ('"
                + origin
                + "','TARIFF','"
                + tariff
                + "','1','2','"
                + f.evidence
                + "','Synthetic future change','"
                + f.actor
                + "',now())");
        rejected(
            s,
            tariff(UUID.randomUUID(), assignment, "2026-04-15", "1", UUID.randomUUID(), f.actor),
            CHECK);
        rejected(
            s,
            tariff(UUID.randomUUID(), assignment, "2026-04-01", "-1", UUID.randomUUID(), f.actor),
            CHECK);
        rejected(
            s,
            tariff(UUID.randomUUID(), assignment, "2026-02-01", "1", UUID.randomUUID(), f.actor),
            UNIQUE);
        rejected(
            s,
            tariffRevision(
                UUID.randomUUID(),
                tariff,
                2,
                "OVERRIDE_ROOM_RENT",
                "2026-02-01",
                "1",
                origin,
                "Synthetic",
                f.actor),
            CHECK);
        rejected(
            s,
            tariffRevision(
                UUID.randomUUID(),
                tariff,
                2,
                "CANCEL_FUTURE",
                "2026-02-01",
                "1",
                origin,
                "Synthetic",
                f.actor),
            CHECK);
        rejected(
            s,
            tariffRevision(
                UUID.randomUUID(),
                tariff,
                2,
                "SUPERSEDE_FUTURE",
                "2026-02-01",
                "-1",
                origin,
                "Synthetic",
                f.actor),
            CHECK);
        rejected(
            s,
            tariffRevision(
                UUID.randomUUID(),
                tariff,
                2,
                "SUPERSEDE_FUTURE",
                "2026-02-01",
                "1",
                null,
                null,
                f.actor),
            CHECK);
        rejected(
            s,
            tariffRevision(
                UUID.randomUUID(),
                tariff,
                2,
                "SUPERSEDE_FUTURE",
                "2026-02-01",
                "1",
                origin,
                "   ",
                f.actor),
            CHECK);
        rejected(
            s,
            tariffRevision(
                UUID.randomUUID(),
                tariff,
                2,
                "SUPERSEDE_FUTURE",
                "2026-02-15",
                "1",
                origin,
                "Synthetic",
                f.actor),
            CHECK);
        rejected(
            s,
            tariffRevision(
                UUID.randomUUID(),
                tariff,
                1,
                "SUPERSEDE_FUTURE",
                "2026-02-01",
                "1",
                origin,
                "Synthetic",
                f.actor),
            UNIQUE);
        rejected(
            s, "UPDATE finance_tariff_revision SET unit_price=1 WHERE id='" + created + "'", CHECK);
        rejected(s, "DELETE FROM finance_tariff_revision WHERE id='" + created + "'", CHECK);
      }
      assertThat(
              scalar(
                  c,
                  "SELECT count(*)::text || '|' || min(action) || '|' || min(unit_price)::text FROM finance_tariff_revision WHERE tariff_id='"
                      + tariff
                      + "'"))
          .isEqualTo("1|CREATED|1500.000000");
    }
  }

  @Test
  @Tag("AC-S2-F15-003-03")
  @Tag("BR-RM-39")
  @Tag("BR-RT-01")
  @Tag("BR-RT-09")
  void tariffPersistenceHasNoRoomRentOrCapacityColumnToOverride() throws Exception {
    var f = fixture();
    try (Connection c = FinanceSchemaFixtureSupport.connect(f.url)) {
      assertThat(
              scalar(
                  c,
                  "SELECT string_agg(column_name, ',' ORDER BY column_name) FROM information_schema.columns WHERE table_schema='public' AND table_name='finance_tariff'"))
          .isEqualTo(
              "actor,assignment_scope,current_revision,effective_month,id,recorded_at,unit_price,utility");
      assertThat(
              scalar(
                  c,
                  "SELECT string_agg(column_name, ',' ORDER BY column_name) FROM information_schema.columns WHERE table_schema='public' AND table_name='finance_tariff_revision'"))
          .isEqualTo(
              "action,actor_id,effective_month,id,reason,recorded_at,revision,source_correction_id,tariff_id,unit_price");
      assertThat(
              scalar(
                  c,
                  "SELECT coalesce(string_agg(table_name || '.' || column_name, ',' ORDER BY table_name, column_name),'') FROM information_schema.columns WHERE table_schema='public' AND table_name LIKE 'finance\\_%' AND column_name ~ '(^|_)(rent|capacity|price)(_|$)'"))
          // Only the tariff's own utility price and the invoice line's reference to the housing
          // rent
          // revision it was attributed from; no Finance-owned rent or capacity value exists.
          .isEqualTo(
              "finance_invoice_line.rent_revision,finance_tariff.unit_price,finance_tariff_revision.unit_price");
      try (var s = c.createStatement()) {
        rejected(
            s,
            "INSERT INTO finance_tariff_revision(id,tariff_id,revision,action,unit_price,effective_month,recorded_at,actor_id) VALUES ('"
                + UUID.randomUUID()
                + "','"
                + UUID.randomUUID()
                + "',1,'ROOM_RENT',1,'2026-02-01',now(),'"
                + f.actor
                + "')",
            CHECK);
      }
    }
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void importAcceptanceIsOneValidatedTransitionAndItsAcceptedRowsAreRetained() throws Exception {
    var f = fixture();
    String digest = "a".repeat(64);
    UUID validated = UUID.randomUUID(), exception = UUID.randomUUID();
    try (Connection c = FinanceSchemaFixtureSupport.connect(f.url);
        var s = c.createStatement()) {
      rejected(
          s, importRow(f, UUID.randomUUID(), "ACCEPTED", "2026-02-01T00:01Z", null, digest), CHECK);
      rejected(
          s,
          importRow(f, UUID.randomUUID(), "VALIDATED", "2026-02-01T00:01Z", null, digest),
          CHECK);
      rejected(s, importRow(f, UUID.randomUUID(), "VALIDATED", null, null, "XYZ"), CHECK);
      UUID self = UUID.randomUUID();
      rejected(s, importRow(f, self, "VALIDATED", null, self, digest), CHECK);

      s.executeUpdate(importRow(f, exception, "EXCEPTION", null, null, digest));
      s.executeUpdate(importRow(f, validated, "VALIDATED", null, exception, digest));
      rejected(
          s,
          "UPDATE finance_import SET outcome='ACCEPTED',revision=1,accepted_by='"
              + f.actor
              + "',accepted_at='2026-02-01T00:01Z' WHERE id='"
              + exception
              + "'",
          CHECK);
      rejected(
          s,
          "UPDATE finance_import SET outcome='ACCEPTED',revision=1,accepted_by='"
              + f.actor
              + "',accepted_at='2026-01-31T23:59Z' WHERE id='"
              + validated
              + "'",
          CHECK);
      rejected(
          s,
          "UPDATE finance_import SET outcome='ACCEPTED',revision=1,accepted_at='2026-02-01T00:01Z' WHERE id='"
              + validated
              + "'",
          CHECK);
      s.executeUpdate(
          "UPDATE finance_import SET outcome='ACCEPTED',revision=1,accepted_by='"
              + f.actor
              + "',accepted_at='2026-02-01T00:01Z' WHERE id='"
              + validated
              + "'");
      rejected(
          s,
          "UPDATE finance_import SET outcome='VALIDATED',revision=2,accepted_at=NULL,accepted_by=NULL WHERE id='"
              + validated
              + "'",
          CHECK);

      UUID reading = UUID.randomUUID(), revision = UUID.randomUUID();
      c.setAutoCommit(false);
      s.executeUpdate(reading(f, reading, revision, "2026-01-31T17:00:00Z", "10", "kWh", 1));
      s.executeUpdate(readingRevision(f, revision, reading, "2026-01-31T17:00:00Z"));
      s.executeUpdate(
          "INSERT INTO finance_import_accepted_row(import_id,row_index,reading_id,reading_revision_id,status) VALUES ('"
              + validated
              + "',0,'"
              + reading
              + "','"
              + revision
              + "','VALID')");
      c.commit();
      c.setAutoCommit(true);
      rejected(
          s,
          "INSERT INTO finance_import_accepted_row(import_id,row_index,reading_id,reading_revision_id,status) VALUES ('"
              + validated
              + "',50000,'"
              + reading
              + "','"
              + revision
              + "','VALID')",
          CHECK);
      rejected(
          s,
          "INSERT INTO finance_import_accepted_row(import_id,row_index,reading_id,reading_revision_id,status) VALUES ('"
              + validated
              + "',1,'"
              + reading
              + "','"
              + revision
              + "','CONFLICT')",
          CHECK);
      rejected(
          s,
          "INSERT INTO finance_import_accepted_row(import_id,row_index,reading_id,reading_revision_id,status) VALUES ('"
              + validated
              + "',1,'"
              + UUID.randomUUID()
              + "','"
              + revision
              + "','DUPLICATE')",
          FOREIGN_KEY);
      rejected(
          s,
          "UPDATE finance_import_accepted_row SET status='DUPLICATE' WHERE import_id='"
              + validated
              + "'",
          CHECK);
      rejected(
          s, "DELETE FROM finance_import_accepted_row WHERE import_id='" + validated + "'", CHECK);
      assertThat(
              scalar(
                  c,
                  "SELECT outcome || '|' || revision || '|' || (accepted_by='"
                      + f.actor
                      + "')::text || '|' || parent_import_id::text FROM finance_import WHERE id='"
                      + validated
                      + "'"))
          .isEqualTo("ACCEPTED|1|true|" + exception);
      assertThat(
              scalar(
                  c,
                  "SELECT outcome || '|' || revision FROM finance_import WHERE id='"
                      + exception
                      + "'"))
          .isEqualTo("EXCEPTION|0");
      assertThat(
              scalar(
                  c,
                  "SELECT count(*)::text || '|' || min(status) FROM finance_import_accepted_row WHERE import_id='"
                      + validated
                      + "'"))
          .isEqualTo("1|VALID");
    }
  }
}
