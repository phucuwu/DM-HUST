package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.support.SharedPostgres;

class MeteringHistorySchemaIT {
  private record Fixture(String url, UUID actor, UUID evidence, UUID meter) {}

  private Fixture fixture() throws Exception {
    String url = FinanceSchemaFixtureSupport.database();
    UUID actor = UUID.randomUUID(), evidence = UUID.randomUUID(), meter = UUID.randomUUID();
    try (Connection c = FinanceSchemaFixtureSupport.connect(url);
        var s = c.createStatement()) {
      var tables = new ArrayList<String>();
      try (var r = s.executeQuery("SELECT tablename FROM pg_tables WHERE schemaname='public'")) {
        while (r.next()) tables.add(r.getString(1));
      }
      assertThat(tables)
          .contains(
              "finance_meter_assignment",
              "finance_meter_assignment_revision",
              "finance_import",
              "finance_reading",
              "finance_reading_revision",
              "finance_tariff",
              "finance_tariff_revision");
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
              + "','ELECTRICITY','kWh','M','m',0)");
    }
    return new Fixture(url, actor, evidence, meter);
  }

  private void reading(Connection c, Fixture f, UUID id, UUID revision, String observed)
      throws Exception {
    try (var s = c.createStatement()) {
      s.executeUpdate(
          "INSERT INTO finance_reading(id,meter_id,observed_at,current_revision,accepted_at,unit,register_value,source_revision) VALUES ('"
              + id
              + "','"
              + f.meter
              + "','"
              + observed
              + "','"
              + revision
              + "',now(),'kWh',1,1)");
    }
  }

  private void revision(Connection c, Fixture f, UUID id, UUID owner, String observed)
      throws Exception {
    try (var s = c.createStatement()) {
      s.executeUpdate(
          "INSERT INTO finance_reading_revision(id,reading_id,revision,register_value,observed_at,evidence_reference,recorded_at,actor_id) VALUES ('"
              + id
              + "','"
              + owner
              + "',1,1,'"
              + observed
              + "','"
              + f.evidence
              + "',now(),'"
              + f.actor
              + "')");
    }
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void currentReadingRevisionMustExistAndBelongToItsParentAtCommit() throws Exception {
    var f = fixture();
    UUID a = UUID.randomUUID(), rev = UUID.randomUUID();
    try (Connection c = FinanceSchemaFixtureSupport.connect(f.url)) {
      c.setAutoCommit(false);
      reading(c, f, a, rev, "2026-01-01T00:00:00Z");
      revision(c, f, rev, a, "2026-01-01T00:00:00Z");
      c.commit();
      reading(c, f, UUID.randomUUID(), rev, "2026-02-01T00:00:00Z");
      assertThatThrownBy(c::commit)
          .isInstanceOf(SQLException.class)
          .extracting("SQLState")
          .isEqualTo("23503");
      c.rollback();
      reading(c, f, UUID.randomUUID(), UUID.randomUUID(), "2026-03-01T00:00:00Z");
      assertThatThrownBy(c::commit)
          .isInstanceOf(SQLException.class)
          .extracting("SQLState")
          .isEqualTo("23503");
      c.rollback();
    }
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void historicalReadingCannotBeUpdatedOrDeleted() throws Exception {
    var f = fixture();
    UUID a = UUID.randomUUID(), rev = UUID.randomUUID();
    try (Connection c = FinanceSchemaFixtureSupport.connect(f.url)) {
      c.setAutoCommit(false);
      reading(c, f, a, rev, "2026-01-01T00:00:00Z");
      revision(c, f, rev, a, "2026-01-01T00:00:00Z");
      c.commit();
      c.setAutoCommit(true);
      try (var s = c.createStatement()) {
        assertThatThrownBy(
                () -> s.executeUpdate("UPDATE finance_reading_revision SET register_value=2"))
            .isInstanceOf(SQLException.class)
            .extracting("SQLState")
            .isEqualTo("23514");
        assertThatThrownBy(() -> s.executeUpdate("DELETE FROM finance_reading_revision"))
            .isInstanceOf(SQLException.class)
            .extracting("SQLState")
            .isEqualTo("23514");
      }
    }
  }

  @Test
  @Tag("AC-S2-F15-003-02")
  void initialTariffNeedsNoFakeCorrectionAndCannotRepeatAssignmentMonth() throws Exception {
    var f = fixture();
    var jdbc =
        new JdbcTemplate(
            new DriverManagerDataSource(
                f.url,
                SharedPostgres.CONTAINER.getUsername(),
                SharedPostgres.CONTAINER.getPassword()));
    var housing = new HousingFixtures(jdbc);
    UUID building = housing.building(1);
    var type =
        housing.roomType(
            "Synthetic-" + UUID.randomUUID(), 1, 100, "ACTIVE", LocalDate.of(2026, 1, 1));
    UUID room = housing.room(building, "1", type, LocalDate.of(2026, 1, 1));
    UUID assignment = UUID.randomUUID(),
        assignmentRevision = UUID.randomUUID(),
        tariff = UUID.randomUUID(),
        tariffRevision = UUID.randomUUID();
    try (Connection c = FinanceSchemaFixtureSupport.connect(f.url)) {
      c.setAutoCommit(false);
      try (var s = c.createStatement()) {
        s.executeUpdate(
            "INSERT INTO finance_meter_assignment(id,meter_id,room_id,utility,effective_from,evidence_reference,current_revision) VALUES ('"
                + assignment
                + "','"
                + f.meter
                + "','"
                + room
                + "','ELECTRICITY','2026-01-01T00:00Z','"
                + f.evidence
                + "','"
                + assignmentRevision
                + "')");
        s.executeUpdate(
            "INSERT INTO finance_meter_assignment_revision(id,assignment_id,revision,effective_from,meter_id,room_id,utility,evidence_reference,recorded_at,actor_id) VALUES ('"
                + assignmentRevision
                + "','"
                + assignment
                + "',1,'2026-01-01T00:00Z','"
                + f.meter
                + "','"
                + room
                + "','ELECTRICITY','"
                + f.evidence
                + "',now(),'"
                + f.actor
                + "')");
        s.executeUpdate(
            "INSERT INTO finance_tariff(id,assignment_scope,utility,effective_month,unit_price,current_revision,actor,recorded_at) VALUES ('"
                + tariff
                + "','"
                + assignment
                + "','ELECTRICITY','2026-01-01',0,'"
                + tariffRevision
                + "','"
                + f.actor
                + "',now())");
        s.executeUpdate(
            "INSERT INTO finance_tariff_revision(id,tariff_id,revision,action,unit_price,effective_month,recorded_at,actor_id) VALUES ('"
                + tariffRevision
                + "','"
                + tariff
                + "',1,'CREATED',0,'2026-01-01',now(),'"
                + f.actor
                + "')");
        c.commit();
        assertThatThrownBy(() ->
                s.executeUpdate(
                    "INSERT INTO finance_tariff(id,assignment_scope,utility,effective_month,unit_price,current_revision,actor,recorded_at) VALUES ('"
                        + UUID.randomUUID()
                        + "','"
                        + assignment
                        + "','ELECTRICITY','2026-01-01',1,'"
                        + UUID.randomUUID()
                        + "','"
                        + f.actor
                        + "',now())"))
            .isInstanceOf(SQLException.class)
            .extracting("SQLState")
            .isEqualTo("23505");
        c.rollback();
      }
    }
  }
}
