package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import liquibase.resource.DirectoryResourceAccessor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import vn.edu.hust.dmhust.modules.accommodation.support.AccommodationFixtures;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * Evidence for the architect's G6 re-check of the S3 draft changesets
 * (specs/014-s2-allocation-residency/schema-draft/s3). Not part of the build: copy it to
 * backend/src/test/java/vn/edu/hust/dmhust/modules/accommodation/infrastructure/persistence/ and
 * run {@code ./mvnw test-compile failsafe:integration-test failsafe:verify
 * -Dit.test=S3SchemaDraftIT} from backend/, with Docker running. Each test starts from a database
 * migrated by main's master changelog (the Sprint 1 state of room_assignment), then applies the
 * drafts as a second changelog, as they would run after main's changesets.
 */
class S3SchemaDraftIT {

  private static final Path DRAFTS =
      Path.of("..", "specs", "014-s2-allocation-residency", "schema-draft", "s3");
  private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final String[] NEW_TABLES = {
    "residency_stay",
    "residency_event",
    "allocation_skip",
    "assignment_outcome_sequence",
    "assignment_outcome"
  };

  @TempDir Path tmp;

  private Connection connection;
  private JdbcTemplate jdbc;
  private AccommodationFixtures fixtures;

  @BeforeEach
  void sprint1Database() throws Exception {
    connection = SharedPostgres.connect(SharedPostgres.freshDatabase());
    new Liquibase(
            "db/changelog/db.changelog-master.xml",
            new ClassLoaderResourceAccessor(),
            new JdbcConnection(connection))
        .update(new Contexts(), new LabelExpression());
    connection.setAutoCommit(true);
    jdbc = new JdbcTemplate(new SingleConnectionDataSource(connection, true));
    fixtures = new AccommodationFixtures(jdbc);
  }

  @AfterEach
  void close() throws SQLException {
    connection.close();
  }

  // --- From Sprint 1 ---------------------------------------------------------------------------

  @Test
  void upgradeBackfillsEveryKindOfLegacyRow() throws Exception {
    UUID room = fixtures.room();
    LocalDate start = LocalDate.of(2027, 1, 10);
    LocalDate end = LocalDate.of(2027, 6, 30);
    UUID openEnded = fixtures.assignment(room, fixtures.student(), "ALLOCATED", start, null);
    UUID bounded = fixtures.assignment(room, fixtures.student(), "ALLOCATED", start, end);
    UUID checkedIn =
        fixtures.assignment(room, fixtures.student(), "CHECKED_IN", LocalDate.of(2026, 12, 1), end);
    UUID checkedOut =
        fixtures.assignment(room, fixtures.student(), "CHECKED_OUT", LocalDate.of(2026, 9, 1), end);
    UUID cancelled = fixtures.assignment(room, fixtures.student(), "CANCELLED", start, end);

    applyDrafts();

    assertThat(instant(openEnded, "effective_start_at")).isEqualTo(midnight(start));
    assertThat(instant(openEnded, "reserved_until")).isNull();
    assertThat(instant(bounded, "reserved_until")).isEqualTo(midnight(end.plusDays(1)));
    assertThat(instant(checkedIn, "reserved_until")).isEqualTo(midnight(end.plusDays(1)));
    // Checked out before the expected end: the reservation ends at the checkout.
    assertThat(instant(checkedOut, "reserved_until")).isEqualTo(AccommodationFixtures.STATUS_AT);
    // Cancelled before the start: an empty range at the start.
    assertThat(instant(cancelled, "reserved_until")).isEqualTo(midnight(start));

    assertThat(column(checkedIn, "stay_id")).isEqualTo(checkedIn.toString());
    assertThat(column(checkedOut, "stay_id")).isEqualTo(checkedOut.toString());
    assertThat(column(openEnded, "stay_id")).isNull();
    assertThat(column(cancelled, "stay_id")).isNull();
    assertThat(
            jdbc.queryForList(
                "SELECT status || '|' || (closed_at IS NULL) FROM residency_stay ORDER BY status DESC",
                String.class))
        .containsExactly("OPEN|true", "CLOSED|false");

    assertThat(column(checkedOut, "end_reason")).isEqualTo("DEPARTURE");
    assertThat(column(cancelled, "cancellation_kind")).isEqualTo("STAFF");
    assertThat(column(checkedIn, "end_reason")).isNull();
    assertThat(column(bounded, "cancellation_kind")).isNull();

    assertThat(draftIds()).hasSize(draftChangesetCount());
  }

  @Test
  void anArrivedLegacyRowWithoutAnArrivalInstantStopsTheUpgrade() throws Exception {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO room_assignment (id, room_id, student_account_id, status, start_date,"
            + " created_at, updated_at) VALUES (?, ?, ?, 'CHECKED_IN', ?, now(), now())",
        id,
        fixtures.room(),
        fixtures.student(),
        LocalDate.of(2026, 12, 1));

    assertThatThrownBy(this::applyDrafts).hasStackTraceContaining("opened_at");

    assertThat(draftIds())
        .contains("accommodation-007-stay-column")
        .doesNotContain("accommodation-007-legacy-stays");
    assertThat(count("residency_stay")).isZero();
    assertThat(column(id, "status")).isEqualTo("CHECKED_IN");
  }

  @Test
  void overlappingLegacyReservationsOfOneStudentStopTheUpgrade() throws Exception {
    UUID student = fixtures.student();
    fixtures.assignment(
        fixtures.room(),
        student,
        "ALLOCATED",
        LocalDate.of(2027, 1, 10),
        LocalDate.of(2027, 6, 30));
    fixtures.assignment(
        fixtures.room(), student, "ALLOCATED", LocalDate.of(2027, 3, 1), LocalDate.of(2027, 8, 31));

    assertThatThrownBy(this::applyDrafts)
        .hasStackTraceContaining("ex_room_assignment_student_overlap");

    assertThat(draftIds()).doesNotContain("accommodation-011-student-overlap-exclusion");
  }

  // --- Fresh database --------------------------------------------------------------------------

  @Test
  void freshDatabaseGetsEveryDraftOnceAndNoRows() throws Exception {
    applyDrafts();
    List<String> first = draftIds();
    applyDrafts();

    assertThat(first).hasSize(draftChangesetCount()).doesNotHaveDuplicates();
    assertThat(draftIds()).isEqualTo(first);
    // The gate of MigrationIT#defaultMigrationsCreateNoSampleRows (AC-S1-F01-007-05) holds:
    // no draft inserts a row (DM-16).
    for (String table : NEW_TABLES) {
      assertThat(count(table)).as(table).isZero();
    }
  }

  @Test
  void everyDraftRollsBackToTheSprint1Schema() throws Exception {
    List<String> before = roomAssignmentColumns();
    applyDrafts();

    drafts().rollback(draftChangesetCount(), (String) null);
    connection.setAutoCommit(true);

    assertThat(roomAssignmentColumns()).isEqualTo(before);
    for (String table : NEW_TABLES) {
      assertThat(jdbc.queryForObject("SELECT to_regclass(?) IS NULL", Boolean.class, table))
          .as(table)
          .isTrue();
    }
  }

  // --- Constraints -----------------------------------------------------------------------------

  @Test
  void oneStudentsReservationsNeverOverlapButMayTouch() throws Exception {
    applyDrafts();
    UUID student = fixtures.student();
    Instant jan = Instant.parse("2027-01-09T17:00:00Z");
    Instant feb = Instant.parse("2027-02-01T00:00:00Z");
    Instant mar = Instant.parse("2027-03-01T00:00:00Z");
    UUID first = allocated(fixtures.room(), student, jan, feb);

    allocated(fixtures.room(), student, feb, mar); // touches at feb: allowed

    assertThat(sqlState(() -> allocated(fixtures.room(), student, jan, mar))).isEqualTo("23P01");
    UUID other = fixtures.student();
    allocated(fixtures.room(), other, jan, null); // open-ended
    assertThat(sqlState(() -> allocated(fixtures.room(), other, mar, null))).isEqualTo("23P01");

    jdbc.update(
        "UPDATE room_assignment SET status = 'CANCELLED', cancelled_at = ?,"
            + " cancellation_kind = 'STAFF' WHERE id = ?",
        Timestamp.from(jan),
        first);
    allocated(fixtures.room(), student, jan, feb); // a cancelled row no longer counts
  }

  @Test
  void stateColumnsAreSetExactlyWhenTheirStatusHolds() throws Exception {
    applyDrafts();
    Instant from = Instant.parse("2027-01-09T17:00:00Z");
    UUID student = fixtures.student();
    UUID row = allocated(fixtures.room(), student, from, from.plusSeconds(86_400));
    UUID stay = stay(student, from);

    assertThat(
            sqlState(() ->
                jdbc.update("UPDATE room_assignment SET stay_id = ? WHERE id = ?", stay, row)))
        .isEqualTo("23514");
    assertThat(
            sqlState(() ->
                jdbc.update(
                    "UPDATE room_assignment SET status = 'CANCELLED', cancelled_at = ? WHERE id = ?",
                    Timestamp.from(from),
                    row)))
        .isEqualTo("23514");
    jdbc.update(
        "UPDATE room_assignment SET status = 'CHECKED_IN', stay_id = ?, checked_in_at = ?"
            + " WHERE id = ?",
        stay,
        Timestamp.from(from),
        row);
    // DM-12: a leftover end_reason on a row that is not CHECKED_OUT is refused.
    assertThat(
            sqlState(() ->
                jdbc.update(
                    "UPDATE room_assignment SET end_reason = 'DEPARTURE' WHERE id = ?", row)))
        .isEqualTo("23514");
  }

  @Test
  void theTwoEventsOfAMoveReferenceEachOtherWithinOneTransaction() throws Exception {
    applyDrafts();
    UUID student = fixtures.student();
    Instant at = Instant.parse("2027-02-01T03:00:00Z");
    UUID row = allocated(fixtures.room(), student, at.minusSeconds(86_400), null);
    UUID out = UUID.randomUUID();
    UUID in = UUID.randomUUID();

    connection.setAutoCommit(false);
    event(out, row, "TRANSFERRED_OUT", at, student, in);
    event(in, row, "TRANSFERRED_IN", at, student, out);
    connection.commit();

    UUID dangling = UUID.randomUUID();
    event(dangling, row, "TRANSFERRED_OUT", at, student, UUID.randomUUID());
    assertThat(sqlState(connection::commit)).isEqualTo("23503");
    connection.rollback();
    connection.setAutoCommit(true);
    assertThat(count("residency_event")).isEqualTo(2);
  }

  @Test
  void eventRulesHold() throws Exception {
    applyDrafts();
    UUID student = fixtures.student();
    Instant at = Instant.parse("2027-02-01T03:00:00Z");
    UUID row = allocated(fixtures.room(), student, at.minusSeconds(86_400), null);
    UUID arrival = UUID.randomUUID();
    event(arrival, row, "ALLOCATED", at, student, null);

    // An arrival recorded before it took effect.
    assertThat(
            sqlState(() ->
                jdbc.update(
                    "INSERT INTO residency_event (id, assignment_id, event_type, effective_at,"
                        + " recorded_at, actor_account_id) VALUES (?, ?, 'CHECKED_IN', ?, ?, ?)",
                    UUID.randomUUID(),
                    row,
                    Timestamp.from(at.plusSeconds(60)),
                    Timestamp.from(at),
                    student)))
        .isEqualTo("23514");
    reversal(arrival, row, at, student);
    assertThat(sqlState(() -> reversal(arrival, row, at, student))).isEqualTo("23505");
    // A reversal needs a reason.
    assertThat(
            sqlState(() ->
                jdbc.update(
                    "INSERT INTO residency_event (id, assignment_id, event_type, effective_at,"
                        + " recorded_at, actor_account_id, target_event_id, old_values,"
                        + " new_values) VALUES (?, ?, 'REVERSED', ?, ?, ?, ?, '{}', '{}')",
                    UUID.randomUUID(),
                    row,
                    Timestamp.from(at),
                    Timestamp.from(at),
                    student,
                    UUID.randomUUID())))
        .isEqualTo("23514");
  }

  @Test
  void theOutcomeSequenceIsCreatedByItsFirstWriterAndCountsWithoutGaps() throws Exception {
    applyDrafts();
    String next =
        "INSERT INTO assignment_outcome_sequence (id, last_sequence) VALUES (1, ?)"
            + " ON CONFLICT (id) DO UPDATE"
            + " SET last_sequence = assignment_outcome_sequence.last_sequence + ?"
            + " RETURNING last_sequence";

    assertThat(jdbc.queryForObject(next, Long.class, 1, 1)).isEqualTo(1L);
    assertThat(jdbc.queryForObject(next, Long.class, 2, 2)).isEqualTo(3L);
    assertThat(count("assignment_outcome_sequence")).isEqualTo(1);
    assertThat(sqlState(() -> jdbc.update("INSERT INTO assignment_outcome_sequence VALUES (2, 0)")))
        .isEqualTo("23514");
  }

  @Test
  void aCancellationDecisionOutcomeNamesItsRequestAndDecision() throws Exception {
    applyDrafts();
    UUID student = fixtures.student();
    UUID room = fixtures.room();
    Instant at = Instant.parse("2027-02-01T03:00:00Z");
    UUID row = allocated(room, student, at, null);

    assertThat(
            sqlState(() ->
                jdbc.update(
                    "INSERT INTO assignment_outcome (sequence, event_id, outcome_type,"
                        + " assignment_id, student_account_id, room_id, effective_at,"
                        + " recorded_at) VALUES (1, ?, 'CANCELLATION_DECIDED', ?, ?, ?, ?, ?)",
                    UUID.randomUUID(),
                    row,
                    student,
                    room,
                    Timestamp.from(at),
                    Timestamp.from(at))))
        .isEqualTo("23514");
    UUID request = fixtures.request(row, "APPROVED", at, student);
    jdbc.update(
        "INSERT INTO assignment_outcome (sequence, event_id, outcome_type, assignment_id,"
            + " student_account_id, room_id, cancellation_request_id, decision, effective_at,"
            + " recorded_at) VALUES (1, ?, 'CANCELLATION_DECIDED', ?, ?, ?, ?, 'APPROVED', ?, ?)",
        UUID.randomUUID(),
        row,
        student,
        room,
        request,
        Timestamp.from(at),
        Timestamp.from(at));
    assertThat(count("assignment_outcome")).isEqualTo(1);
  }

  // --- Helpers ---------------------------------------------------------------------------------

  private Liquibase drafts() throws Exception {
    Path dir = tmp.resolve("draft");
    Files.createDirectories(dir.resolve("s3"));
    try (Stream<Path> files = Files.list(DRAFTS)) {
      for (Path file : files.filter(f -> f.toString().endsWith(".xml")).toList()) {
        Files.copy(
            file,
            dir.resolve("s3").resolve(file.getFileName()),
            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      }
    }
    Files.writeString(
        dir.resolve("s3-master.xml"),
        """
        <?xml version="1.0" encoding="UTF-8"?>
        <databaseChangeLog xmlns="http://www.liquibase.org/xml/ns/dbchangelog"
            xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
            xsi:schemaLocation="http://www.liquibase.org/xml/ns/dbchangelog https://www.liquibase.org/xml/ns/dbchangelog/dbchangelog-latest.xsd">
          <includeAll path="s3/" relativeToChangelogFile="true" errorIfMissingOrEmpty="true"/>
        </databaseChangeLog>
        """);
    return new Liquibase(
        "s3-master.xml", new DirectoryResourceAccessor(dir), new JdbcConnection(connection));
  }

  private void applyDrafts() throws Exception {
    try {
      drafts().update(new Contexts(), new LabelExpression());
    } finally {
      connection.setAutoCommit(true);
    }
  }

  private int draftChangesetCount() throws Exception {
    int n = 0;
    try (Stream<Path> files = Files.list(DRAFTS)) {
      for (Path file : files.filter(f -> f.toString().endsWith(".xml")).toList()) {
        n += Files.readString(file).split("<changeSet ", -1).length - 1;
      }
    }
    return n;
  }

  private List<String> draftIds() {
    return jdbc.queryForList(
        "SELECT id FROM databasechangelog WHERE filename LIKE '%s3/%' ORDER BY orderexecuted",
        String.class);
  }

  private List<String> roomAssignmentColumns() {
    return jdbc.queryForList(
        "SELECT column_name FROM information_schema.columns WHERE table_name = 'room_assignment'"
            + " ORDER BY ordinal_position",
        String.class);
  }

  private UUID allocated(UUID room, UUID student, Instant from, Instant until) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO room_assignment (id, room_id, student_account_id, status, start_date,"
            + " effective_start_at, reserved_until, created_at, updated_at)"
            + " VALUES (?, ?, ?, 'ALLOCATED', ?, ?, ?, now(), now())",
        id,
        room,
        student,
        LocalDate.ofInstant(from, ZONE),
        Timestamp.from(from),
        until == null ? null : Timestamp.from(until));
    return id;
  }

  private UUID stay(UUID student, Instant openedAt) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO residency_stay (id, student_account_id, status, opened_at, created_at,"
            + " updated_at) VALUES (?, ?, 'OPEN', ?, now(), now())",
        id,
        student,
        Timestamp.from(openedAt));
    return id;
  }

  private void event(UUID id, UUID assignment, String type, Instant at, UUID actor, UUID linked) {
    jdbc.update(
        "INSERT INTO residency_event (id, assignment_id, event_type, effective_at, recorded_at,"
            + " actor_account_id, linked_event_id) VALUES (?, ?, ?, ?, ?, ?, ?)",
        id,
        assignment,
        type,
        Timestamp.from(at),
        Timestamp.from(at),
        actor,
        linked);
  }

  private void reversal(UUID target, UUID assignment, Instant at, UUID actor) {
    jdbc.update(
        "INSERT INTO residency_event (id, assignment_id, event_type, effective_at, recorded_at,"
            + " actor_account_id, reason, target_event_id, old_values, new_values)"
            + " VALUES (?, ?, 'REVERSED', ?, ?, ?, 'Recorded by mistake', ?, '{}', '{}')",
        UUID.randomUUID(),
        assignment,
        Timestamp.from(at),
        Timestamp.from(at),
        actor,
        target);
  }

  private Instant instant(UUID assignment, String column) {
    Timestamp t =
        jdbc.queryForObject(
            "SELECT " + column + " FROM room_assignment WHERE id = ?", Timestamp.class, assignment);
    return t == null ? null : t.toInstant();
  }

  private String column(UUID assignment, String column) {
    return jdbc.queryForObject(
        "SELECT " + column + "::text FROM room_assignment WHERE id = ?", String.class, assignment);
  }

  private long count(String table) {
    return jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class);
  }

  private static Instant midnight(LocalDate date) {
    return date.atStartOfDay(ZONE).toInstant();
  }

  private interface Action {
    void run() throws Exception;
  }

  private static String sqlState(Action action) {
    try {
      action.run();
    } catch (Exception e) {
      for (Throwable t = e; t != null; t = t.getCause()) {
        if (t instanceof SQLException sql && sql.getSQLState() != null) {
          return sql.getSQLState();
        }
      }
      throw new AssertionError("No SQL state in " + e, e);
    }
    throw new AssertionError("The statement succeeded");
  }
}
