package vn.edu.hust.dmhust.system;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * TC-S3-F22-003-03: the post-run integrity checks of {@code qa/load/integrity.sql} on known data.
 *
 * <p>The script runs as psql would run it: meta-commands dropped, statements in order, the first
 * column of each result kept. Its tables are shadowed by session-local temporary tables with only
 * the columns it reads. PostgreSQL resolves {@code pg_temp} first, so the shared test database is
 * never read or written. A stay's {@code expected_end_date} is its last day, inclusive ({@code
 * ReservationInterval.ofStay}): stays [Jan 1, Jan 2] and [Jan 2, Jan 3] in a one-bed room overlap
 * on Jan 2, while [Jan 1, Jan 2] and [Jan 3, Jan 4] do not (Codex finding 2 on PR #312).
 */
class IntegritySqlIT extends PostgresIT {

  private static final Path SCRIPT =
      Path.of("..", "qa", "load", "integrity.sql").toAbsolutePath().normalize();

  @Autowired private DataSource dataSource;

  @Test
  @Tag("AC-S3-F22-003-03")
  void staysSharingALastAndFirstDayOverfillAOneBedRoom() throws Exception {
    // TC-S3-F22-003-03
    assertThat(capacityLine("2027-01-01", "2027-01-02", "2027-01-02", "2027-01-03"))
        .startsWith("FAIL capacity: rooms over bed capacity = 1");
  }

  @Test
  @Tag("AC-S3-F22-003-03")
  void backToBackStaysFitAOneBedRoom() throws Exception {
    // TC-S3-F22-003-03
    assertThat(capacityLine("2027-01-01", "2027-01-02", "2027-01-03", "2027-01-04"))
        .startsWith("PASS capacity: rooms over bed capacity = 0");
  }

  @Test
  @Tag("AC-S3-F22-003-03")
  void anOpenEndedStayOverlapsEveryLaterOne() throws Exception {
    // TC-S3-F22-003-03
    assertThat(capacityLine("2027-01-01", null, "2027-03-01", "2027-03-02"))
        .startsWith("FAIL capacity: rooms over bed capacity = 1");
  }

  /** Two reserving stays in one one-bed room; the script's capacity line. */
  private String capacityLine(String start1, String end1, String start2, String end2)
      throws Exception {
    try (Connection c = dataSource.getConnection();
        Statement s = c.createStatement()) {
      boolean autoCommit = c.getAutoCommit();
      c.setAutoCommit(true);
      try {
        shadowTables(s);
        UUID room = UUID.randomUUID();
        UUID version = UUID.randomUUID();
        s.execute(
            "INSERT INTO room_type_capacity_version (id, bed_capacity) VALUES ('"
                + version
                + "', 1)");
        s.execute(
            "INSERT INTO room_type_association (id, room_id, capacity_version_id, effective_from,"
                + " created_at) VALUES (gen_random_uuid(), '"
                + room
                + "', '"
                + version
                + "', DATE '2026-01-01', now())");
        insertStay(s, room, start1, end1);
        insertStay(s, room, start2, end2);
        List<String> lines = run(s);
        return lines.stream()
            .filter(l -> l.contains(" capacity: "))
            .findFirst()
            .orElseThrow(() -> new AssertionError("no capacity line in " + lines));
      } finally {
        s.execute("DISCARD TEMP");
        c.setAutoCommit(autoCommit);
      }
    }
  }

  private static void insertStay(Statement s, UUID room, String start, String end)
      throws Exception {
    s.execute(
        "INSERT INTO room_assignment (id, room_id, status, start_date, expected_end_date)"
            + " VALUES (gen_random_uuid(), '"
            + room
            + "', 'CHECKED_IN', DATE '"
            + start
            + "', "
            + (end == null ? "NULL" : "DATE '" + end + "'")
            + ")");
  }

  /** Temporary tables with the columns the script reads; they hide the real ones. */
  private static void shadowTables(Statement s) throws Exception {
    s.execute("DISCARD TEMP");
    s.execute(
        "CREATE TEMP TABLE room_assignment (id uuid, room_id uuid, status varchar(20),"
            + " start_date date, expected_end_date date)");
    s.execute(
        "CREATE TEMP TABLE room_type_association (id uuid, room_id uuid, capacity_version_id uuid,"
            + " effective_from date, created_at timestamptz)");
    s.execute("CREATE TEMP TABLE room_type_capacity_version (id uuid, bed_capacity int)");
    s.execute(
        "CREATE TEMP TABLE accommodation_application (student_account_id uuid, intake_id uuid,"
            + " status varchar(20))");
    s.execute("CREATE TEMP TABLE finance_invoice (id uuid, month_result_id uuid)");
    s.execute(
        "CREATE TEMP TABLE finance_month_result (id uuid, student_account_id uuid,"
            + " billing_month varchar(7))");
    s.execute("CREATE TEMP TABLE notice (id uuid)");
    s.execute("CREATE TEMP TABLE user_account (id uuid)");
  }

  /** Runs the script as psql would and returns the first column of every row it prints. */
  private static List<String> run(Statement s) throws Exception {
    StringBuilder sql = new StringBuilder();
    for (String line : Files.readAllLines(SCRIPT, StandardCharsets.UTF_8)) {
      if (!line.startsWith("\\")) {
        sql.append(line).append('\n');
      }
    }
    List<String> out = new ArrayList<>();
    for (String statement : sql.toString().split(";\\s*\\n")) {
      String body = statement.replaceAll("(?m)^\\s*--.*$", "").trim();
      if (body.isEmpty()) {
        continue;
      }
      if (s.execute(body)) {
        try (ResultSet rs = s.getResultSet()) {
          while (rs.next()) {
            out.add(rs.getString(1));
          }
        }
      }
    }
    return out;
  }
}
