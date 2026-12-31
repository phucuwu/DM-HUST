package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.changelog.ChangeSet;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import vn.edu.hust.dmhust.modules.accommodation.support.AccommodationFixtures;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * S2-F14 T053: the S3 changesets accommodation-004 to accommodation-014 in the master changelog, on
 * a fresh PostgreSQL 17 database per test. An upgrade starts from the changesets before them (the
 * Sprint 1 state of {@code room_assignment}) with legacy rows, then runs the rest of the master.
 * The changesets of S4 (accommodation-015, 016), S6 (017) and S5 (018 to 020) are tested at the
 * end.
 */
class AccommodationMigrationIT {

  private static final String MASTER = "db/changelog/db.changelog-master.xml";
  private static final Pattern S3_ID = Pattern.compile("accommodation-(\\d{3})-.*");
  private static final Pattern S4_ID = Pattern.compile("accommodation-01[56]-.*");
  private static final Pattern S5_ID = Pattern.compile("accommodation-0(18|19|20)-.*");
  private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final String[] NEW_TABLES = {
    "residency_stay",
    "residency_event",
    "allocation_skip",
    "assignment_outcome_sequence",
    "assignment_outcome"
  };

  private Connection connection;
  private JdbcTemplate jdbc;
  private AccommodationFixtures fixtures;

  @BeforeEach
  void sprint1Database() throws Exception {
    String url =
        SharedPostgres.templateDatabase(
            "accommodation-pre-s3",
            templateUrl -> {
              try (Connection c = SharedPostgres.connect(templateUrl);
                  Liquibase master = master(c, null)) {
                master.update(indexOfFirstS3(master), new Contexts(), new LabelExpression());
              }
            });
    connection = SharedPostgres.connect(url);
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
  @Tag("AC-S2-F14-001-07")
  void upgradeBackfillsEveryKindOfLegacyRow() throws Exception {
    LocalDate start = LocalDate.of(2027, 1, 10);
    LocalDate end = LocalDate.of(2027, 6, 30);
    UUID openEnded = legacy(fixtures.student(), "ALLOCATED", start, null);
    UUID bounded = legacy(fixtures.student(), "ALLOCATED", start, end);
    UUID checkedIn = legacy(fixtures.student(), "CHECKED_IN", LocalDate.of(2026, 12, 1), end);
    UUID checkedOut = legacy(fixtures.student(), "CHECKED_OUT", LocalDate.of(2026, 9, 1), end);
    UUID cancelled = legacy(fixtures.student(), "CANCELLED", start, end);

    upgrade();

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

    assertThat(s3Ids()).hasSize(s3ChangesetCount());
  }

  @Test
  @Tag("AC-S2-F14-001-07")
  void theBackfillUsesTheConfiguredBusinessZone() throws Exception {
    LocalDate start = LocalDate.of(2027, 1, 10);
    LocalDate end = LocalDate.of(2027, 6, 30);
    UUID bounded = legacy(fixtures.student(), "ALLOCATED", start, end);

    upgrade("Europe/Paris");

    ZoneId paris = ZoneId.of("Europe/Paris");
    assertThat(instant(bounded, "effective_start_at"))
        .isEqualTo(start.atStartOfDay(paris).toInstant());
    assertThat(instant(bounded, "reserved_until"))
        .isEqualTo(end.plusDays(1).atStartOfDay(paris).toInstant());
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

    assertThatThrownBy(this::upgrade).hasStackTraceContaining("opened_at");

    assertThat(s3Ids())
        .contains("accommodation-007-stay-column")
        .doesNotContain("accommodation-007-legacy-stays");
    assertThat(count("residency_stay")).isZero();
    assertThat(column(id, "status")).isEqualTo("CHECKED_IN");
  }

  @Test
  @Tag("AC-S2-F14-001-09")
  void overlappingLegacyReservationsOfOneStudentStopTheUpgrade() throws Exception {
    UUID student = fixtures.student();
    legacy(student, "ALLOCATED", LocalDate.of(2027, 1, 10), LocalDate.of(2027, 6, 30));
    legacy(student, "ALLOCATED", LocalDate.of(2027, 3, 1), LocalDate.of(2027, 8, 31));

    assertThatThrownBy(this::upgrade).hasStackTraceContaining("ex_room_assignment_student_overlap");

    assertThat(s3Ids()).doesNotContain("accommodation-011-student-overlap-exclusion");
  }

  // --- Fresh database --------------------------------------------------------------------------

  @Test
  void freshDatabaseGetsEveryChangesetOnceAndNoRows() throws Exception {
    updateAll();
    List<String> first = s3Ids();
    updateAll();

    assertThat(first).hasSize(s3ChangesetCount()).doesNotHaveDuplicates();
    assertThat(s3Ids()).isEqualTo(first);
    // The gate of MigrationIT#defaultMigrationsCreateNoSampleRows (AC-S1-F01-007-05) holds:
    // no S3 changeset inserts a row (DM-16).
    for (String table : NEW_TABLES) {
      assertThat(count(table)).as(table).isZero();
    }
  }

  @Test
  void everyS3ChangesetRollsBackToTheSprint1Schema() throws Exception {
    List<String> before = roomAssignmentColumns();
    try {
      Liquibase master = master(null);
      master.update(s3ChangesetCount(), new Contexts(), new LabelExpression());
      connection.setAutoCommit(true);
      assertThat(s3Ids()).hasSize(s3ChangesetCount());

      master(null).rollback(s3ChangesetCount(), (String) null);
    } finally {
      connection.setAutoCommit(true);
    }

    assertThat(roomAssignmentColumns()).isEqualTo(before);
    for (String table : NEW_TABLES) {
      assertThat(jdbc.queryForObject("SELECT to_regclass(?) IS NULL", Boolean.class, table))
          .as(table)
          .isTrue();
    }
  }

  // --- Constraints -----------------------------------------------------------------------------

  @Test
  @Tag("AC-S2-F14-001-09")
  void oneStudentsReservationsNeverOverlapButMayTouch() throws Exception {
    upgrade();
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
    upgrade();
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
    upgrade();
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
    upgrade();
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
    upgrade();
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
    upgrade();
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

  // --- S4: accommodation-015 and accommodation-016 --------------------------------------------

  @Test
  @Tag("AC-S2-F14-002-07")
  void onlyAnArrivedAssignmentHasBothAnApplicationAndAPredecessor() throws Exception {
    updateAll();
    UUID student = fixtures.student();
    Instant from = Instant.parse("2027-01-09T17:00:00Z");
    Instant change = Instant.parse("2027-02-01T00:00:00Z");
    UUID previous = allocated(fixtures.room(), student, from, change);
    UUID next = allocated(fixtures.room(), student, change, null);
    jdbc.update(
        "UPDATE room_assignment SET application_id = ? WHERE id = ?", application(student), next);
    String link = "UPDATE room_assignment SET previous_assignment_id = ? WHERE id = ?";

    assertThat(sqlState(() -> jdbc.update(link, previous, next))).isEqualTo("23514");
    jdbc.update(
        "UPDATE room_assignment SET status = 'CHECKED_IN', stay_id = ?, checked_in_at = ?"
            + " WHERE id = ?",
        stay(student, from),
        Timestamp.from(change),
        next);
    assertThat(jdbc.update(link, previous, next)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F14-006-02")
  void aStayHasOneClearanceThatIsNotVoid() throws Exception {
    updateAll();
    UUID student = fixtures.student();
    Instant at = Instant.parse("2027-02-01T03:00:00Z");
    UUID row = allocated(fixtures.room(), student, at.minusSeconds(86_400), null);
    UUID stay = stay(student, at);
    UUID departure = UUID.randomUUID();
    event(departure, row, "ALLOCATED", at, student, null);
    UUID first = clearance(stay, departure, "PENDING");

    assertThat(sqlState(() -> clearance(stay, departure, "PENDING"))).isEqualTo("23505");
    assertThat(sqlState(() -> clearance(stay(student, at), departure, "FINAL")))
        .as("final without its instant")
        .isEqualTo("23514");
    assertThat(
            sqlState(() -> jdbc.update("UPDATE clearance SET status = 'VOID' WHERE id = ?", first)))
        .as("void without its instant and reason")
        .isEqualTo("23514");
    assertThat(
            sqlState(() ->
                jdbc.update(
                    "UPDATE clearance SET finance_reference_id = ? WHERE id = ?",
                    UUID.randomUUID(),
                    first)))
        .as("a finance reference without its revision")
        .isEqualTo("23514");
    jdbc.update(
        "UPDATE clearance SET status = 'VOID', voided_at = now(), void_reason = 'Reversed'"
            + " WHERE id = ?",
        first);
    clearance(stay, departure, "PENDING");
    assertThat(count("clearance")).isEqualTo(2);
  }

  @Test
  void theS4ChangesetsRollBackToTheS3Schema() throws Exception {
    upgrade();
    String before = originCheck();
    int s4 = (int) ids(master(null)).stream().filter(S4_ID.asMatchPredicate()).count();
    assertThat(s4).isEqualTo(5);
    try {
      master(null).update(s4, new Contexts(), new LabelExpression());
      connection.setAutoCommit(true);
      assertThat(originCheck()).isNotEqualTo(before);
      assertThat(count("clearance")).isZero();

      master(null).rollback(s4, (String) null);
    } finally {
      connection.setAutoCommit(true);
    }

    assertThat(originCheck()).isEqualTo(before);
    assertThat(jdbc.queryForObject("SELECT to_regclass('clearance') IS NULL", Boolean.class))
        .isTrue();
  }

  // --- S6: accommodation-017 -------------------------------------------------------------------

  @Test
  @Tag("AC-S2-F14-007-06")
  void aReversedAssignmentHoldsNoTimeAndLeavesRoomForAnotherSuccessor() throws Exception {
    updateAll();
    UUID student = fixtures.student();
    Instant from = Instant.parse("2027-01-09T17:00:00Z");
    Instant move = Instant.parse("2027-02-01T00:00:00Z");
    UUID source = allocated(fixtures.room(), student, from, move);
    UUID stay = stay(student, from);
    UUID mistaken = successor(student, source, stay, move);

    assertThat(sqlState(() -> successor(fixtures.student(), source, stay, move)))
        .as("one successor each")
        .isEqualTo("23505");
    jdbc.update("UPDATE room_assignment SET status = 'REVERSED' WHERE id = ?", mistaken);

    successor(student, source, stay, move);
    assertThat(count("room_assignment")).isEqualTo(3);
    assertThat(
            sqlState(() ->
                jdbc.update("UPDATE room_assignment SET stay_id = NULL WHERE id = ?", mistaken)))
        .as("it keeps its stay")
        .isEqualTo("23514");
  }

  @Test
  void theS6ChangesetsRollBackToTheS4Schema() throws Exception {
    upgrade();
    runS4();
    String before = statusCheck();
    try {
      master(null).update(4, new Contexts(), new LabelExpression());
      connection.setAutoCommit(true);
      assertThat(statusCheck()).contains("REVERSED");

      master(null).rollback(4, (String) null);
    } finally {
      connection.setAutoCommit(true);
    }

    assertThat(statusCheck()).isEqualTo(before).doesNotContain("REVERSED");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM pg_constraint WHERE conname = 'uq_room_assignment_previous'",
                Long.class))
        .isEqualTo(1);
  }

  // --- S5: accommodation-018 to accommodation-020 ----------------------------------------------

  @Test
  @Tag("AC-S2-F14-006-03")
  void aFinalClearanceHasAnEvaluationThatBlocksNothing() throws Exception {
    updateAll();
    UUID clearance = pendingClearance();
    String evaluate =
        "UPDATE clearance SET evaluated_at = now(), finance_reference_at = now(),"
            + " finance_ledger_revision = 3, finance_student_revision = 2,"
            + " blocking_categories = ?::jsonb, status = ?,"
            + " finalized_at = CASE WHEN ? = 'FINAL' THEN now() END WHERE id = ?";

    assertThat(
            sqlState(() ->
                jdbc.update("UPDATE clearance SET evaluated_at = now() WHERE id = ?", clearance)))
        .as("half an evaluation")
        .isEqualTo("23514");
    assertThat(
            sqlState(() ->
                jdbc.update(
                    "UPDATE clearance SET status = 'FINAL', finalized_at = now() WHERE id = ?",
                    clearance)))
        .as("final without an evaluation")
        .isEqualTo("23514");
    assertThat(
            sqlState(() ->
                jdbc.update(evaluate, "[\"FINANCE_INCOMPLETE\"]", "FINAL", "FINAL", clearance)))
        .as("final while something blocks")
        .isEqualTo("23514");
    assertThat(sqlState(() -> jdbc.update(evaluate, "{}", "PENDING", "PENDING", clearance)))
        .as("not a list")
        .isEqualTo("23514");
    assertThat(jdbc.update(evaluate, "[\"FINANCE_INCOMPLETE\"]", "PENDING", "PENDING", clearance))
        .isEqualTo(1);
    assertThat(jdbc.update(evaluate, "[]", "FINAL", "FINAL", clearance)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F14-006-07")
  @Tag("AC-S2-F14-006-08")
  void aFinanceEventRaisesOneItemAndAResolutionIsComplete() throws Exception {
    updateAll();
    UUID clearance = pendingClearance();
    UUID event = UUID.randomUUID();
    reviewItem(clearance, event, "[\"POSITIVE_POSTED_BALANCE\"]");

    assertThat(sqlState(() -> reviewItem(clearance, event, "[\"POSITIVE_POSTED_BALANCE\"]")))
        .isEqualTo("23505");
    assertThat(sqlState(() -> reviewItem(clearance, UUID.randomUUID(), "[]"))).isEqualTo("23514");
    assertThat(sqlState(() -> jdbc.update("UPDATE clearance_review_item SET resolved_at = now()")))
        .as("resolved by nobody")
        .isEqualTo("23514");
    assertThat(
            sqlState(() -> jdbc.update("UPDATE clearance_review_item SET resolution_note = 'x'")))
        .as("a note on an open item")
        .isEqualTo("23514");
    assertThat(
            sqlState(() ->
                jdbc.update(
                    "INSERT INTO finance_feed_checkpoint (feed_name, position, updated_at)"
                        + " VALUES ('F', 0, now())")))
        .isEqualTo("23514");
  }

  @Test
  void theS5ChangesetsRollBackToTheS6Schema() throws Exception {
    upgrade();
    runS4();
    int s5 = (int) ids(master(null)).stream().filter(S5_ID.asMatchPredicate()).count();
    assertThat(s5).isEqualTo(7);
    try {
      master(null).update(4, new Contexts(), new LabelExpression());
      connection.setAutoCommit(true);
      List<String> before = clearanceShape();
      master(null).update(s5, new Contexts(), new LabelExpression());
      connection.setAutoCommit(true);
      assertThat(clearanceShape()).isNotEqualTo(before).contains("clearance_review_item.id");

      master(null).rollback(s5, (String) null);
      connection.setAutoCommit(true);
      assertThat(clearanceShape()).isEqualTo(before);
    } finally {
      connection.setAutoCommit(true);
    }
  }

  /** Every column and constraint of the clearance tables. */
  private List<String> clearanceShape() {
    return jdbc.queryForList(
        "SELECT table_name || '.' || column_name FROM information_schema.columns"
            + " WHERE table_name IN ('clearance', 'clearance_review_item',"
            + " 'finance_feed_checkpoint')"
            + " UNION ALL SELECT conname FROM pg_constraint"
            + " WHERE conrelid = 'clearance'::regclass ORDER BY 1",
        String.class);
  }

  private UUID pendingClearance() {
    UUID student = fixtures.student();
    Instant at = Instant.parse("2027-02-01T03:00:00Z");
    UUID row = allocated(fixtures.room(), student, at.minusSeconds(86_400), null);
    UUID departure = UUID.randomUUID();
    event(departure, row, "ALLOCATED", at, student, null);
    return clearance(stay(student, at), departure, "PENDING");
  }

  private int reviewItem(UUID clearance, UUID financeEvent, String blocks) {
    return jdbc.update(
        "INSERT INTO clearance_review_item (id, clearance_id, raised_at, finance_event_id,"
            + " blocking_categories) VALUES (?, ?, now(), ?, ?::jsonb)",
        UUID.randomUUID(),
        clearance,
        financeEvent,
        blocks);
  }

  private void runS4() throws Exception {
    try {
      master(null).update(5, new Contexts(), new LabelExpression());
    } finally {
      connection.setAutoCommit(true);
    }
  }

  private String statusCheck() {
    return jdbc.queryForObject(
        "SELECT pg_get_constraintdef(oid) FROM pg_constraint"
            + " WHERE conname = 'ck_room_assignment_status'",
        String.class);
  }

  /** The CHECKED_IN side of a transfer from {@code previous}. */
  private UUID successor(UUID student, UUID previous, UUID stay, Instant at) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO room_assignment (id, room_id, student_account_id, status, start_date,"
            + " effective_start_at, previous_assignment_id, stay_id, checked_in_at, created_at,"
            + " updated_at) VALUES (?, ?, ?, 'CHECKED_IN', ?, ?, ?, ?, ?, now(), now())",
        id,
        fixtures.room(),
        student,
        LocalDate.ofInstant(at, ZONE),
        Timestamp.from(at),
        previous,
        stay,
        Timestamp.from(at));
    return id;
  }

  // --- Helpers ---------------------------------------------------------------------------------

  private String originCheck() {
    return jdbc.queryForObject(
        "SELECT pg_get_constraintdef(oid) FROM pg_constraint"
            + " WHERE conname = 'ck_room_assignment_origin'",
        String.class);
  }

  private UUID clearance(UUID stay, UUID departure, String status) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO clearance (id, stay_id, departure_event_id, status, opened_at, created_at,"
            + " updated_at) VALUES (?, ?, ?, ?, now(), now(), now())",
        id,
        stay,
        departure,
        status);
    return id;
  }

  private UUID application(UUID student) {
    UUID intake = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO intake (id, name, allocation_closes_at, created_at, created_by)"
            + " VALUES (?, 'Fixture intake', now(), now(), ?)",
        intake,
        student);
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO accommodation_application (id, reference, intake_id, student_account_id,"
            + " status, stay_start, stay_end, claims_disability, claims_hardship,"
            + " declaration_accepted, submitted_at, application_time, revision)"
            + " VALUES (?, 'A-FIXTURE', ?, ?, 'APPROVED', '2027-02-01', '2027-06-30', false,"
            + " false, true, now(), now(), 1)",
        id,
        intake,
        student);
    return id;
  }

  /** The production master; {@code zone} null leaves the changelog's own default zone. */
  private Liquibase master(String zone) throws Exception {
    return master(connection, zone);
  }

  private static Liquibase master(Connection target, String zone) throws Exception {
    Liquibase liquibase =
        new Liquibase(MASTER, new ClassLoaderResourceAccessor(), new JdbcConnection(target));
    if (zone != null) {
      liquibase.setChangeLogParameter("dms.businessTimezone", zone);
    }
    return liquibase;
  }

  private void upgrade() throws Exception {
    upgrade(null);
  }

  private void upgrade(String zone) throws Exception {
    try {
      // The S3 changesets are the next ones to run; the modules after them are not needed here.
      long missing = s3ChangesetCount() - s3Ids().size();
      if (missing > 0) {
        master(zone).update((int) missing, new Contexts(), new LabelExpression());
      }
    } finally {
      connection.setAutoCommit(true);
    }
  }

  /** The whole master, as an application start runs it. */
  private void updateAll() throws Exception {
    try {
      master(null).update(new Contexts(), new LabelExpression());
    } finally {
      connection.setAutoCommit(true);
    }
  }

  private static boolean isS3(String changesetId) {
    Matcher id = S3_ID.matcher(changesetId);
    return id.matches()
        && Integer.parseInt(id.group(1)) >= 4
        && Integer.parseInt(id.group(1)) <= 14;
  }

  private static List<String> ids(Liquibase master) throws Exception {
    return master.getDatabaseChangeLog().getChangeSets().stream().map(ChangeSet::getId).toList();
  }

  private static int indexOfFirstS3(Liquibase master) throws Exception {
    return ids(master).indexOf("accommodation-004-effective-start-column");
  }

  private int s3ChangesetCount() throws Exception {
    return (int) ids(master(null)).stream().filter(AccommodationMigrationIT::isS3).count();
  }

  private List<String> s3Ids() {
    return jdbc
        .queryForList("SELECT id FROM databasechangelog ORDER BY orderexecuted", String.class)
        .stream()
        .filter(AccommodationMigrationIT::isS3)
        .toList();
  }

  /** A Sprint 1 row, written before the S3 columns exist. */
  private UUID legacy(UUID student, String status, LocalDate start, LocalDate expectedEnd) {
    UUID id = UUID.randomUUID();
    Timestamp at = Timestamp.from(AccommodationFixtures.STATUS_AT);
    boolean arrived = status.equals("CHECKED_IN") || status.equals("CHECKED_OUT");
    jdbc.update(
        "INSERT INTO room_assignment (id, room_id, student_account_id, status, start_date,"
            + " expected_end_date, checked_in_at, checked_out_at, cancelled_at, created_at,"
            + " updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, now(), now())",
        id,
        fixtures.room(),
        student,
        status,
        start,
        expectedEnd,
        arrived ? at : null,
        status.equals("CHECKED_OUT") ? at : null,
        status.equals("CANCELLED") ? at : null);
    return id;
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
