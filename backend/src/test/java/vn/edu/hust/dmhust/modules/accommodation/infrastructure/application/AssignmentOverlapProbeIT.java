package vn.edu.hust.dmhust.modules.accommodation.infrastructure.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.accommodation.support.AccommodationFixtures;
import vn.edu.hust.dmhust.modules.application.contract.AssignmentOverlapProbe;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * Contract C-13: accommodation's answer to 2.04's overlap question
 * (specs/013-s2-applications/contracts/allocation-queue.md r2 §6, and the "Probe" row of §7, whose
 * D AC is chosen by D: AC-S2-F14-001-11, the reservation interval). Every assignment is a fixture:
 * no 2.05 command writes one before S3.
 */
class AssignmentOverlapProbeIT extends PostgresIT {

  private static final LocalDate JAN_10 = LocalDate.of(2027, 1, 10);
  private static final LocalDate JUN_30 = LocalDate.of(2027, 6, 30);
  private static final LocalDate JUL_1 = LocalDate.of(2027, 7, 1);

  @Autowired AssignmentOverlapProbe probe;
  @Autowired JdbcTemplate jdbc;
  @Autowired TransactionTemplate transactions;

  private AccommodationFixtures fixtures;
  private UUID student;

  @BeforeEach
  void fixtures() {
    fixtures = new AccommodationFixtures(jdbc);
    student = fixtures.student();
  }

  private void holds(String status, LocalDate start, LocalDate expectedEnd) {
    fixtures.assignment(fixtures.room(), student, status, start, expectedEnd);
  }

  private boolean overlaps(LocalDate start, LocalDate endInclusive) {
    return probe.hasOverlappingAssignment(student, start, endInclusive);
  }

  @Test
  @Tag("AC-S2-F14-001-11")
  @Tag("BR-RM-40")
  void bothEndsCountAndTheNextDayIsFree() {
    holds("ALLOCATED", JAN_10, JUN_30);

    assertThat(overlaps(JUL_1, LocalDate.of(2027, 12, 31)))
        .as("30 June end, 1 July start")
        .isFalse();
    assertThat(overlaps(JUN_30, LocalDate.of(2027, 12, 31))).as("shares the last day").isTrue();
    assertThat(overlaps(LocalDate.of(2026, 9, 1), JAN_10)).as("shares the first day").isTrue();
    assertThat(overlaps(LocalDate.of(2026, 9, 1), JAN_10.minusDays(1))).isFalse();
    assertThat(overlaps(LocalDate.of(2027, 3, 1), LocalDate.of(2027, 3, 1))).as("inside").isTrue();
    assertThat(overlaps(LocalDate.of(2026, 9, 1), LocalDate.of(2027, 12, 31)))
        .as("around")
        .isTrue();
  }

  @Test
  @Tag("AC-S2-F14-001-11")
  @Tag("BR-RM-40")
  void aCheckedInResidentCountsThroughTheExpectedEndOnly() {
    // Still CheckedIn after the expected end (an overstay): the next stay of the student is not
    // an overlap, as the reservation interval of [DEC2] BA-1 ends at 00:00 on E + 1.
    holds("CHECKED_IN", LocalDate.of(2026, 9, 1), JUN_30);

    assertThat(overlaps(JUN_30, JUN_30)).isTrue();
    assertThat(overlaps(JUL_1, LocalDate.of(2028, 6, 30))).isFalse();
  }

  @Test
  @Tag("AC-S2-F14-001-11")
  void anUnknownExpectedEndOverlapsEveryLaterDay() {
    holds("CHECKED_IN", LocalDate.of(2026, 9, 1), null);

    assertThat(overlaps(LocalDate.of(2030, 1, 1), LocalDate.of(2030, 6, 30))).isTrue();
    assertThat(overlaps(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 8, 31))).isFalse();
  }

  @Test
  @Tag("AC-S2-F14-001-11")
  void cancelledAndCheckedOutAssignmentsNeverCount() {
    holds("CANCELLED", JAN_10, JUN_30);
    holds("CHECKED_OUT", JAN_10, JUN_30);

    assertThat(overlaps(JAN_10, JUN_30)).isFalse();
  }

  @Test
  @Tag("AC-S2-F14-001-11")
  void anotherStudentsAssignmentNeverCounts() {
    fixtures.assignment(fixtures.room(), fixtures.student(), "ALLOCATED", JAN_10, JUN_30);

    assertThat(overlaps(JAN_10, JUN_30)).isFalse();
  }

  @Test
  @Tag("AC-S2-F14-001-11")
  void itReadsInsideTheCallersTransaction() {
    // B calls the probe inside its own write transaction: a row that transaction wrote, not yet
    // committed, is seen, and the rollback leaves nothing behind.
    Boolean seen =
        transactions.execute(status -> {
          holds("ALLOCATED", JAN_10, JUN_30);
          boolean answer = overlaps(JAN_10, JAN_10);
          status.setRollbackOnly();
          return answer;
        });

    assertThat(seen).isTrue();
    assertThat(overlaps(JAN_10, JAN_10)).isFalse();
  }

  @Test
  @Tag("AC-S2-F14-001-11")
  void aReversedRangeIsRefused() {
    assertThatThrownBy(() -> overlaps(JUN_30, JAN_10)).isInstanceOf(IllegalArgumentException.class);
  }
}
