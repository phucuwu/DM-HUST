package vn.edu.hust.dmhust.modules.accommodation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.CancellationRequestRow;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.OwnRoomAssignmentResult;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.ReadRoomAssignmentHandler;
import vn.edu.hust.dmhust.modules.accommodation.support.AccommodationIT;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ErrorKind;

/** S2-F14 T027: a student's own assignments through the read handler (US-S2-F14-008). */
class OwnRoomAssignmentReadIT extends AccommodationIT {

  private static final LocalDate START = LocalDate.of(2027, 1, 5);
  private static final PageRequest FIRST = PageRequest.of(0, 20, Sort.by("id"));

  @Autowired private ReadRoomAssignmentHandler handler;

  private UUID student;

  @BeforeEach
  void setUp() {
    student = fixtures.student();
  }

  @Test
  @Tag("AC-S2-F14-008-01")
  @Tag("BR-RM-40")
  void upcomingFollowsTheBusinessDateOfTheExpectedEnd() {
    assertThat(upcoming("ALLOCATED", LocalDate.of(2027, 1, 10))).isTrue();
    assertThat(upcoming("ALLOCATED", LocalDate.of(2027, 1, 9))).isFalse();
    assertThat(upcoming("ALLOCATED", null)).isTrue();
    for (String status : List.of("CHECKED_IN", "CHECKED_OUT", "CANCELLED")) {
      assertThat(upcoming(status, LocalDate.of(2027, 6, 30))).as(status).isFalse();
    }
  }

  @Test
  @Tag("AC-S2-F14-008-01")
  void upcomingEndsAtMidnightBusinessTime() {
    UUID id =
        fixtures.assignment(
            fixtures.room(), student, "ALLOCATED", START, LocalDate.of(2027, 1, 10));

    clock.set(Instant.parse("2027-01-10T16:59:59.999999Z"));
    assertThat(asStudent(student, () -> handler.readOwn(id)).upcoming()).isTrue();

    clock.set(Instant.parse("2027-01-10T17:00:00Z"));
    assertThat(asStudent(student, () -> handler.readOwn(id)).upcoming()).isFalse();
  }

  @Test
  @Tag("AC-S2-F14-008-01")
  @Tag("BR-RM-15")
  void listsOwnAssignmentsWithLabelsAndRequestsNewestFirst() {
    UUID allocated = fixtures.assignment(fixtures.room(), student, "ALLOCATED", START, null);
    UUID inactiveRoom = fixtures.room();
    UUID past =
        fixtures.assignment(
            inactiveRoom,
            student,
            "CHECKED_OUT",
            LocalDate.of(2026, 1, 5),
            LocalDate.of(2026, 6, 30));
    jdbc.update("UPDATE room SET status = 'INACTIVE' WHERE id = ?", inactiveRoom);
    UUID older =
        fixtures.request(allocated, "WITHDRAWN", Instant.parse("2027-01-08T00:00:00Z"), null);
    UUID newer =
        fixtures.request(allocated, "PENDING", Instant.parse("2027-01-09T00:00:00Z"), null);

    Page<OwnRoomAssignmentResult> page = asStudent(student, () -> handler.listOwn(FIRST));

    assertThat(page.getTotalElements()).isEqualTo(2);
    assertThat(page.getContent())
        .extracting(r -> r.assignment().id())
        .containsExactly(allocated, past);
    OwnRoomAssignmentResult first = page.getContent().getFirst();
    assertThat(first.cancellationRequests())
        .extracting(CancellationRequestRow::id)
        .containsExactly(newer, older);
    OwnRoomAssignmentResult second = page.getContent().get(1);
    assertThat(second.room().roomId()).isEqualTo(inactiveRoom);
    assertThat(second.room().status()).isEqualTo("INACTIVE");
    assertThat(second.room().floor()).isEqualTo("3");
    assertThat(second.cancellationRequests()).isEmpty();
  }

  @Test
  @Tag("AC-S1-F02-005-02")
  @Tag("AC-S2-F14-008-02")
  @Tag("BR-AUTH-04")
  void anotherStudentsAssignmentIsNeverShown() {
    UUID other = fixtures.allocated(fixtures.student());
    UUID own = fixtures.allocated(student);

    Page<OwnRoomAssignmentResult> page = asStudent(student, () -> handler.listOwn(FIRST));

    assertThat(page.getContent()).extracting(r -> r.assignment().id()).containsExactly(own);
    assertThatThrownBy(() -> asStudent(student, () -> handler.readOwn(other)))
        .isInstanceOfSatisfying(
            DomainException.class, e -> assertThat(e.kind()).isEqualTo(ErrorKind.NOT_FOUND));
  }

  @Test
  @Tag("AC-S2-F14-008-01")
  void readingChangesNothing() {
    UUID own = fixtures.allocated(student);
    fixtures.request(own, "PENDING", Instant.parse("2027-01-09T00:00:00Z"), null);
    List<Map<String, Object>> assignmentsBefore =
        jdbc.queryForList("SELECT * FROM room_assignment ORDER BY id");
    List<Map<String, Object>> requestsBefore =
        jdbc.queryForList("SELECT * FROM cancellation_request ORDER BY id");

    asStudent(student, () -> handler.listOwn(FIRST));
    asStudent(student, () -> handler.readOwn(own));

    assertThat(jdbc.queryForList("SELECT * FROM room_assignment ORDER BY id"))
        .isEqualTo(assignmentsBefore);
    assertThat(jdbc.queryForList("SELECT * FROM cancellation_request ORDER BY id"))
        .isEqualTo(requestsBefore);
  }

  private boolean upcoming(String status, LocalDate expectedEnd) {
    UUID owner = fixtures.student(); // one student's reservations never overlap
    UUID id = fixtures.assignment(fixtures.room(), owner, status, START, expectedEnd);
    return asStudent(owner, () -> handler.readOwn(id)).upcoming();
  }
}
