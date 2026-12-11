package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import vn.edu.hust.dmhust.modules.accommodation.support.AccommodationIT;

/**
 * S2-F14 T007: the constraints of {@code cancellation_request} (changesets accommodation-002 and
 * 003), on a real PostgreSQL. Rows are inserted with JDBC so that each constraint is tested on its
 * own. Deletion is not tested: no port deletes a request.
 */
class CancellationRequestSchemaIT extends AccommodationIT {

  private static final Timestamp AT = Timestamp.from(Instant.parse("2027-01-10T05:00:00Z"));

  private UUID assignment;

  @BeforeEach
  void setUp() {
    assignment = fixtures.allocated(fixtures.student());
  }

  @Test
  @Tag("AC-S2-F14-004-01")
  void blankReasonIsRefused() {
    assertState("23514", () -> insert(assignment, "   ", "PENDING", null, null, null));
  }

  @Test
  @Tag("AC-S2-F14-004-01")
  void reasonHoldsOneThousandCodePointsAndNoMore() {
    String emoji = "😀";
    UUID first = fixtures.allocated(fixtures.student());
    assertThatCode(() -> insert(first, emoji.repeat(1000), "PENDING", null, null, null))
        .doesNotThrowAnyException();
    assertState("22001", () -> insert(assignment, emoji.repeat(1001), "PENDING", null, null, null));
  }

  @Test
  void unknownStatusIsRefused() {
    assertState("23514", () -> insert(assignment, "x", "OPEN", null, null, null));
  }

  @Test
  @Tag("AC-S2-F14-004-03")
  void withdrawnTimeIsSetExactlyWhenWithdrawn() {
    assertState("23514", () -> insert(assignment, "x", "WITHDRAWN", null, null, null));
    assertState("23514", () -> insert(assignment, "x", "PENDING", AT, null, null));
    assertThatCode(() -> insert(assignment, "x", "WITHDRAWN", AT, null, null))
        .doesNotThrowAnyException();
  }

  @Test
  void decisionIsSetExactlyWhenDecided() {
    UUID reviewer = fixtures.student();
    assertState("23514", () -> insert(assignment, "x", "APPROVED", null, null, null));
    assertState("23514", () -> insert(assignment, "x", "REJECTED", null, AT, null));
    assertState("23514", () -> insert(assignment, "x", "PENDING", null, AT, reviewer));
    assertThatCode(() -> insert(assignment, "x", "REJECTED", null, AT, reviewer))
        .doesNotThrowAnyException();
  }

  @Test
  @Tag("AC-S2-F14-004-01")
  void onePendingRequestPerAssignment() {
    insert(assignment, "first", "PENDING", null, null, null);
    assertState("23505", () -> insert(assignment, "second", "PENDING", null, null, null));
  }

  @Test
  @Tag("AC-S2-F14-004-01")
  @Tag("AC-S2-F14-004-03")
  void aWithdrawnRequestDoesNotBlockANewPendingOne() {
    insert(assignment, "first", "WITHDRAWN", AT, null, null);
    assertThatCode(() -> insert(assignment, "second", "PENDING", null, null, null))
        .doesNotThrowAnyException();
  }

  @Test
  void unknownAssignmentIsRefused() {
    assertState("23503", () -> insert(UUID.randomUUID(), "x", "PENDING", null, null, null));
  }

  private void insert(
      UUID assignmentId,
      String reason,
      String status,
      Timestamp withdrawnAt,
      Timestamp decidedAt,
      UUID decidedBy) {
    jdbc.update(
        "INSERT INTO cancellation_request (id, assignment_id, reason, status, submitted_at,"
            + " withdrawn_at, decided_at, decided_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
        UUID.randomUUID(),
        assignmentId,
        reason,
        status,
        AT,
        withdrawnAt,
        decidedAt,
        decidedBy);
  }

  private static void assertState(String sqlState, Runnable insert) {
    assertThatThrownBy(insert::run)
        .isInstanceOf(DataAccessException.class)
        .satisfies(e -> {
          Throwable cause = e;
          while (cause != null && !(cause instanceof SQLException)) {
            cause = cause.getCause();
          }
          assertThat(cause).as("SQL exception").isNotNull();
          assertThat(((SQLException) cause).getSQLState()).isEqualTo(sqlState);
        });
  }
}
