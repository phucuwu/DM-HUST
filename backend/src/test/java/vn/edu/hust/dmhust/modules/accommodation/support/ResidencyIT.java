package vn.edu.hust.dmhust.modules.accommodation.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.hust.dmhust.modules.accommodation.application.cancellationrequest.ManageAssignmentCancellationHandler;
import vn.edu.hust.dmhust.modules.accommodation.application.cancellationrequest.ManageCancellationRequestHandler;
import vn.edu.hust.dmhust.modules.accommodation.application.residency.CheckInResult;
import vn.edu.hust.dmhust.modules.accommodation.application.residency.CheckoutResult;
import vn.edu.hust.dmhust.modules.accommodation.application.residency.ManageResidencyEventHandler;
import vn.edu.hust.dmhust.modules.accommodation.application.residency.ManageResidencyHandler;
import vn.edu.hust.dmhust.modules.accommodation.application.residency.TransferResult;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.ReadStaffAssignmentHandler;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.StaffAssignmentResult;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyEvent;
import vn.edu.hust.dmhust.platform.error.DomainException;

/** Base of the S4 and S6 tests: assignments made by the real allocation, then lived in. */
public abstract class ResidencyIT extends AllocationIT {

  protected static final LocalDate JUL_1 = LocalDate.of(2027, 7, 1);
  protected static final LocalDate DEC_31 = LocalDate.of(2027, 12, 31);

  /** 09:00 in Hanoi on 1 February 2027, the first day of the usual stay. */
  protected static final Instant ARRIVAL = hanoi(FEB_1, 9);

  @Autowired protected ManageResidencyHandler residency;
  @Autowired private ManageResidencyEventHandler eventHandler;
  @Autowired protected ManageAssignmentCancellationHandler cancellations;
  @Autowired protected ManageCancellationRequestHandler studentRequests;
  @Autowired protected ReadStaffAssignmentHandler staffReads;

  protected static Instant hanoi(LocalDate day, int hour) {
    return day.atStartOfDay(java.time.ZoneOffset.ofHours(7)).plusHours(hour).toInstant();
  }

  /** An ALLOCATED assignment of 1 February to 30 June, for a new student. */
  protected UUID allocated(UUID roomId) {
    return allocated(roomId, studying(), FEB_1, JUN_30);
  }

  protected UUID allocated(UUID roomId, UUID student, LocalDate start, LocalDate end) {
    return allocate(roomId, apply(student, 0, start, end)).assignment().id();
  }

  /** A resident of {@code roomId} since {@link #ARRIVAL}; the clock stands at the arrival. */
  protected UUID resident(UUID roomId) {
    UUID id = allocated(roomId);
    clock.set(ARRIVAL);
    checkIn(id, null);
    return id;
  }

  protected CheckInResult checkIn(UUID assignment, Instant at) {
    return asStaff(staff, () -> residency.checkIn(assignment, at));
  }

  protected TransferResult transfer(UUID assignment, UUID target, Instant at) {
    return asStaff(staff, () -> residency.transfer(assignment, target, at, "Broken heater", null));
  }

  protected CheckoutResult checkOut(UUID assignment, Instant at) {
    return asStaff(staff, () -> residency.checkOut(assignment, at, "Leaves early"));
  }

  protected ManageResidencyEventHandler events() {
    return eventHandler;
  }

  protected ResidencyEvent correct(UUID event, Instant at) {
    return asStaff(staff, () -> eventHandler.correct(event, at, "Typed wrongly"));
  }

  protected ResidencyEvent reverse(UUID event) {
    return asStaff(staff, () -> eventHandler.reverse(event, "Recorded by mistake"));
  }

  protected StaffAssignmentResult cancel(UUID assignment) {
    return asStaff(staff, () -> cancellations.cancel(assignment, "Never came", null));
  }

  protected UUID request(UUID assignment) {
    return asStudent(
            studentOf(assignment), () -> studentRequests.submit(assignment, "Found a flat"))
        .id();
  }

  protected UUID studentOf(UUID assignment) {
    return (UUID) row(assignment).get("student_account_id");
  }

  protected Map<String, Object> row(UUID assignment) {
    return fixtures.assignmentRow(assignment);
  }

  protected Instant time(UUID assignment, String column) {
    Object value = row(assignment).get(column);
    return value == null ? null : ((java.sql.Timestamp) value).toInstant();
  }

  protected String status(UUID assignment) {
    return (String) row(assignment).get("status");
  }

  protected List<String> events(UUID assignment) {
    return jdbc.queryForList(
        "SELECT event_type FROM residency_event WHERE assignment_id = ?"
            + " ORDER BY recorded_at, stay_revision NULLS FIRST",
        String.class,
        assignment);
  }

  protected UUID event(UUID assignment, String type) {
    return jdbc.queryForObject(
        "SELECT id FROM residency_event WHERE assignment_id = ? AND event_type = ?"
            + " ORDER BY recorded_at DESC, stay_revision DESC LIMIT 1",
        UUID.class,
        assignment,
        type);
  }

  protected List<String> outcomes(UUID assignment) {
    return jdbc.queryForList(
        "SELECT outcome_type FROM assignment_outcome WHERE assignment_id = ? ORDER BY sequence",
        String.class,
        assignment);
  }

  /** Everything 2.05 has stored, and every finance table, but not the audit trail. */
  protected Map<String, Object> state() {
    return Map.of(
        "assignments", jdbc.queryForList("SELECT * FROM room_assignment ORDER BY id"),
        "stays", jdbc.queryForList("SELECT * FROM residency_stay ORDER BY id"),
        "requests", jdbc.queryForList("SELECT * FROM cancellation_request ORDER BY id"),
        "clearances", jdbc.queryForList("SELECT * FROM clearance ORDER BY id"),
        "events", count("residency_event"),
        "outcomes", count("assignment_outcome"),
        "applications", jdbc.queryForList("SELECT * FROM accommodation_application ORDER BY id"));
  }

  /** Refused with {@code code}: nothing changed but one REJECTED audit row on the target. */
  protected void assertRefusal(String event, UUID target, String code, Runnable command) {
    Map<String, Object> before = state();
    long rejected = rejections(event, target, code);

    assertThatThrownBy(command::run)
        .isInstanceOfSatisfying(DomainException.class, e -> assertThat(e.code()).isEqualTo(code));

    assertThat(state()).as("nothing changed").isEqualTo(before);
    assertThat(rejections(event, target, code)).isEqualTo(rejected + 1);
  }

  private long rejections(String event, UUID target, String code) {
    return fixtures.auditRows(event, target, "REJECTED").stream()
        .filter(r -> code.equals(r.get("reason")))
        .count();
  }

  /** NOT_FOUND, with no trace at all: not even an audit row. */
  protected void assertHidden(Runnable command) {
    Map<String, Object> before = state();
    long audits = count("audit_event");

    assertThatThrownBy(command::run)
        .isInstanceOfSatisfying(
            DomainException.class, e -> assertThat(e.code()).isEqualTo("NOT_FOUND"));

    assertThat(state()).isEqualTo(before);
    assertThat(count("audit_event")).isEqualTo(audits);
  }

  /** The most students in the room at one instant: residents who left count until they left. */
  protected int peak(UUID roomId) {
    return jdbc.queryForObject(
        "WITH held AS (SELECT student_account_id, effective_start_at AS a,"
            + " CASE status WHEN 'CHECKED_OUT' THEN checked_out_at ELSE reserved_until END AS b"
            + " FROM room_assignment WHERE room_id = ?"
            + " AND status IN ('ALLOCATED', 'CHECKED_IN', 'CHECKED_OUT'))"
            + " SELECT COALESCE(max(n), 0) FROM (SELECT (SELECT count(DISTINCT o.student_account_id)"
            + " FROM held o WHERE o.a <= h.a AND (o.b IS NULL OR o.b > h.a)) AS n FROM held h) c",
        Integer.class,
        roomId);
  }

  protected void roomStatus(UUID roomId, String status) {
    jdbc.update("UPDATE room SET status = ? WHERE id = ?", status, roomId);
  }
}
