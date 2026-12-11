package vn.edu.hust.dmhust.modules.accommodation.support;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;

/**
 * Accommodation rows written straight to the database, for tests (S2-F14 T013). No Sprint 2 slice
 * before S3 writes {@code room_assignment}, so assignments are fixtures; requests are fixtures only
 * where a test needs a state the S1 commands cannot reach (APPROVED, REJECTED).
 */
public final class AccommodationFixtures {

  /** The instant set on {@code checked_in_at}, {@code checked_out_at} or {@code cancelled_at}. */
  public static final Instant STATUS_AT = Instant.parse("2027-01-02T03:00:00Z");

  private final JdbcTemplate jdbc;
  private final HousingFixtures housing;

  public AccommodationFixtures(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
    this.housing = new HousingFixtures(jdbc);
  }

  public HousingFixtures housing() {
    return housing;
  }

  /** An AVAILABLE room on floor 3 of a new building, with a 4-bed type. */
  public UUID room() {
    LocalDate since = LocalDate.of(2026, 1, 1);
    return housing.room(housing.building(10), "3", housing.roomType(4, since), since);
  }

  /** A student account (PENDING profile) to own assignments in handler-level tests. */
  public UUID student() {
    return housing.student();
  }

  /** An assignment; CHECKED_IN, CHECKED_OUT and CANCELLED rows get their instants set. */
  public UUID assignment(
      UUID roomId, UUID studentAccountId, String status, LocalDate start, LocalDate expectedEnd) {
    UUID id = UUID.randomUUID();
    Timestamp at = Timestamp.from(STATUS_AT);
    boolean checkedIn = status.equals("CHECKED_IN") || status.equals("CHECKED_OUT");
    jdbc.update(
        "INSERT INTO room_assignment (id, room_id, student_account_id, status, start_date,"
            + " expected_end_date, checked_in_at, checked_out_at, cancelled_at, created_at,"
            + " updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, now(), now())",
        id,
        roomId,
        studentAccountId,
        status,
        start,
        expectedEnd,
        checkedIn ? at : null,
        status.equals("CHECKED_OUT") ? at : null,
        status.equals("CANCELLED") ? at : null);
    return id;
  }

  /** An ALLOCATED assignment from 2027-01-10 to 2027-06-30 in a new room. */
  public UUID allocated(UUID studentAccountId) {
    return assignment(
        room(),
        studentAccountId,
        "ALLOCATED",
        LocalDate.of(2027, 1, 10),
        LocalDate.of(2027, 6, 30));
  }

  /** A request row; WITHDRAWN, APPROVED and REJECTED rows get the columns their state needs. */
  public UUID request(UUID assignmentId, String status, Instant submittedAt, UUID decidedBy) {
    UUID id = UUID.randomUUID();
    Timestamp later = Timestamp.from(submittedAt.plusSeconds(60));
    boolean decided = status.equals("APPROVED") || status.equals("REJECTED");
    jdbc.update(
        "INSERT INTO cancellation_request (id, assignment_id, reason, status, submitted_at,"
            + " withdrawn_at, decided_at, decided_by) VALUES (?, ?, 'Fixture reason', ?, ?, ?, ?,"
            + " ?)",
        id,
        assignmentId,
        status,
        Timestamp.from(submittedAt),
        status.equals("WITHDRAWN") ? later : null,
        decided ? later : null,
        decided ? decidedBy : null);
    return id;
  }

  public long count(String table) {
    return housing.count(table);
  }

  /** Requests of one assignment. */
  public long requests(UUID assignmentId) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM cancellation_request WHERE assignment_id = ?",
        Long.class,
        assignmentId);
  }

  /** Audit rows of one event, target and outcome ({@code SUCCESS} or {@code REJECTED}). */
  public List<Map<String, Object>> auditRows(String eventType, Object targetId, String outcome) {
    return jdbc.queryForList(
        "SELECT * FROM audit_event WHERE event_type = ? AND target_id = ? AND outcome = ?",
        eventType,
        targetId.toString(),
        outcome);
  }

  /** Every audit row of one event type that names this actor. */
  public long auditRowsBy(String eventType, UUID actor) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM audit_event WHERE event_type = ? AND actor_account_id = ?",
        Long.class,
        eventType,
        actor);
  }

  /** The whole row of an assignment, to prove it did not change. */
  public Map<String, Object> assignmentRow(UUID id) {
    return jdbc.queryForMap("SELECT * FROM room_assignment WHERE id = ?", id);
  }
}
