package vn.edu.hust.dmhust.system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.PasswordHasher;
import vn.edu.hust.dmhust.system.Actor.Reply;

/**
 * TC-S3-F22-003-05, schema half: the SQL of {@code qa/seed/generate_seed.py} loads into the schema
 * that Liquibase builds, gives the counts its arguments ask for, never puts more students in a room
 * than its beds, and every seeded account signs in through {@code POST /api/auth/login} with the
 * password whose hash the application's own {@link PasswordHasher} produced. The default output's
 * guard is shown to refuse this database, whose name does not end in {@code _load}.
 *
 * <p>The generator runs as a separate Python process; without Python on the PATH the test is
 * aborted (JUnit SKIPPED), never passed. Afterwards the rows that depend on the database's real
 * clock (the open intake, the CheckedIn assignments and stays, the notices) are deleted, so the
 * other integration tests sharing this database do not see a resident population or an open intake
 * they did not create. The accounts, rooms and buildings stay; nothing else refers to them.
 */
class LoadSeedSchemaIT extends SystemIT {

  private static final int STUDENTS = 40;
  private static final int SEED = 20261230;
  private static final String LOAD_PASSWORD = "load seed schema check passphrase";
  private static final String STUDENT_EMAILS = "load-student-%@example.invalid";

  @Autowired private PasswordHasher hasher;

  @TempDir Path dir;

  @Test
  @Tag("AC-S3-F22-003-05")
  void theSeedLoadsIntoTheSchemaWithinCapacityAndEverySeededAccountSignsIn() throws Exception {
    // TC-S3-F22-003-05
    String python = python();
    Assumptions.assumeTrue(python != null, "no python or python3 on the PATH");
    Path generator = Path.of("..", "qa", "seed", "generate_seed.py").toAbsolutePath().normalize();
    assertThat(generator).exists();
    Path hashFile = dir.resolve("hash.txt");
    Files.writeString(hashFile, hasher.hash(LOAD_PASSWORD) + "\n", StandardCharsets.UTF_8);

    // The default output carries the guard, which refuses a database not named *_load.
    Path guarded = dir.resolve("guarded.sql");
    run(python, generator, hashFile, guarded, "--students", "4");
    String guardedSql = Files.readString(guarded, StandardCharsets.UTF_8);
    assertThat(guardedSql).contains("DO $guard$");
    long accountsBefore = count("SELECT count(*) FROM user_account");
    assertThatThrownBy(() -> executeScript(guardedSql))
        .hasStackTraceContaining("does not end in _load");
    assertThat(count("SELECT count(*) FROM user_account")).isEqualTo(accountsBefore);

    Path out = dir.resolve("seed.sql");
    run(
        python,
        generator,
        hashFile,
        out,
        "--students",
        Integer.toString(STUDENTS),
        "--staff-finance",
        "2",
        "--staff-accommodation",
        "2",
        "--skip-db-guard");
    String sql = Files.readString(out, StandardCharsets.UTF_8);
    assertThat(sql).doesNotContain(LOAD_PASSWORD).doesNotContain("$guard$");
    try {
      executeScript(sql);
      assertCounts();
      assertCapacity();
      assertSignIn();
    } finally {
      removeClockDependentRows();
    }
  }

  private void assertCounts() {
    assertThat(
            count(
                "SELECT count(*) FROM user_account WHERE login_email LIKE ?"
                    + " AND classification = 'STUDENT' AND is_active",
                STUDENT_EMAILS))
        .isEqualTo(STUDENTS);
    assertThat(
            count(
                "SELECT count(*) FROM student s JOIN user_account a ON a.id = s.account_id"
                    + " JOIN account_role r ON r.account_id = a.id AND r.role_code = 'STUDENT'"
                    + " WHERE a.login_email LIKE ? AND s.profile_status = 'APPROVED'"
                    + " AND s.enrollment_status = 'STUDYING'",
                STUDENT_EMAILS))
        .isEqualTo(STUDENTS);
    assertThat(
            count(
                "SELECT count(*) FROM account_role r JOIN user_account a ON a.id = r.account_id"
                    + " WHERE a.login_email LIKE 'load-finance-%@example.invalid'"
                    + " AND r.role_code = 'FINANCE_STAFF'"))
        .isEqualTo(2);
    assertThat(
            count(
                "SELECT count(*) FROM staff_building_assignment s JOIN user_account a"
                    + " ON a.id = s.account_id JOIN building b ON b.id = s.building_id"
                    + " WHERE a.login_email LIKE 'load-accommodation-%@example.invalid'"
                    + " AND b.code = 'LOAD01' AND s.ended_at IS NULL"))
        .isEqualTo(2);
    assertThat(
            count(
                "SELECT count(*) FROM staff_scope s JOIN user_account a ON a.id = s.account_id"
                    + " WHERE a.login_email LIKE 'load-accommodation-%@example.invalid'"
                    + " AND s.revision = 1"))
        .as("each member's scope row, which a locked scope read needs")
        .isEqualTo(2);
    assertThat(
            count(
                "SELECT count(*) FROM room r JOIN building b ON b.id = r.building_id"
                    + " WHERE b.code = 'LOAD01'"))
        .isEqualTo(STUDENTS / 4);
    assertThat(
            count(
                "SELECT count(*) FROM room_assignment ra JOIN user_account a"
                    + " ON a.id = ra.student_account_id JOIN residency_stay st ON st.id = ra.stay_id"
                    + " WHERE a.login_email LIKE ? AND ra.status = 'CHECKED_IN'"
                    + " AND st.status = 'OPEN'",
                STUDENT_EMAILS))
        .isEqualTo(STUDENTS);
    assertThat(count("SELECT count(*) FROM notice WHERE source_event_id LIKE ?", seedEvents()))
        .isEqualTo(STUDENTS * 10L);
    assertThat(
            count(
                "SELECT count(*) FROM intake WHERE name = ? AND published_at IS NOT NULL"
                    + " AND cancelled_at IS NULL AND opens_at <= now() AND now() < closes_at",
                "Load intake " + SEED))
        .as("one published intake, open now")
        .isEqualTo(1);
  }

  private void assertCapacity() {
    assertThat(
            count(
                "SELECT count(*) FROM (SELECT r.id, cv.bed_capacity, count(ra.id) AS residents"
                    + " FROM room r JOIN building b ON b.id = r.building_id"
                    + " JOIN room_type_association rta ON rta.room_id = r.id"
                    + " JOIN room_type_capacity_version cv ON cv.id = rta.capacity_version_id"
                    + " LEFT JOIN room_assignment ra ON ra.room_id = r.id"
                    + " AND ra.status IN ('ALLOCATED', 'CHECKED_IN')"
                    + " WHERE b.code = 'LOAD01' GROUP BY r.id, cv.bed_capacity) x"
                    + " WHERE residents > bed_capacity"))
        .as("no room over capacity")
        .isZero();
    assertThat(
            count(
                "SELECT COALESCE(max(n), 0) FROM (SELECT count(*) AS n FROM room_assignment ra"
                    + " JOIN user_account a ON a.id = ra.student_account_id"
                    + " WHERE a.login_email LIKE ? GROUP BY ra.room_id) x",
                STUDENT_EMAILS))
        .isEqualTo(4);
  }

  private void assertSignIn() {
    List<String> emails = new ArrayList<>();
    for (int n = 1; n <= STUDENTS; n++) {
      emails.add(String.format("load-student-%05d@example.invalid", n));
    }
    for (String email : emails) {
      Actor student = new Actor(mvc, json, email, email, LOAD_PASSWORD);
      Reply login = student.signIn();
      assertThat(login.status()).as("%s: %s", email, login).isEqualTo(200);
      if (email.endsWith("00001@example.invalid") || email.endsWith("00040@example.invalid")) {
        Reply rooms = student.get("/api/me/room-assignments");
        assertThat(rooms.status()).as(rooms.toString()).isEqualTo(200);
        assertThat(rooms.data().get("items")).hasSize(1);
        assertThat(rooms.data().get("items").get(0).get("status").asText()).isEqualTo("CHECKED_IN");
        Reply notices = student.get("/api/me/notices?size=100");
        assertThat(notices.status()).as(notices.toString()).isEqualTo(200);
        assertThat(notices.data().get("totalElements").asLong()).isEqualTo(10);
      }
    }
    for (String staff :
        List.of(
            "load-finance-01@example.invalid",
            "load-finance-02@example.invalid",
            "load-accommodation-01@example.invalid",
            "load-accommodation-02@example.invalid")) {
      Reply login = new Actor(mvc, json, staff, staff, LOAD_PASSWORD).signIn();
      assertThat(login.status()).as("%s: %s", staff, login).isEqualTo(200);
    }
  }

  private void removeClockDependentRows() {
    jdbc.update("DELETE FROM notice WHERE source_event_id LIKE ?", seedEvents());
    jdbc.update(
        "DELETE FROM room_assignment WHERE student_account_id IN"
            + " (SELECT id FROM user_account WHERE login_email LIKE ?)",
        STUDENT_EMAILS);
    jdbc.update(
        "DELETE FROM residency_stay WHERE student_account_id IN"
            + " (SELECT id FROM user_account WHERE login_email LIKE ?)",
        STUDENT_EMAILS);
    jdbc.update("DELETE FROM intake WHERE name = ?", "Load intake " + SEED);
  }

  /**
   * Runs the whole script, with its own BEGIN and COMMIT, on one connection; a failure is rolled
   * back there, so the pooled connection never goes back with an aborted transaction.
   */
  private void executeScript(String sql) {
    jdbc.execute((java.sql.Connection connection) -> {
      try (java.sql.Statement statement = connection.createStatement()) {
        try {
          statement.execute(sql);
        } catch (java.sql.SQLException failed) {
          statement.execute("ROLLBACK");
          throw failed;
        }
      }
      return null;
    });
  }

  private static String seedEvents() {
    return "load-seed-" + SEED + "-%";
  }

  private static void run(String python, Path generator, Path hash, Path out, String... extra)
      throws IOException, InterruptedException {
    List<String> command = new ArrayList<>(List.of(python, generator.toString()));
    command.addAll(List.of("--password-hash-file", hash.toString(), "--out", out.toString()));
    command.addAll(List.of(extra));
    Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
    String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
    assertThat(process.waitFor(120, TimeUnit.SECONDS)).isTrue();
    assertThat(process.exitValue()).as(output).isZero();
  }

  /** {@code python3} or {@code python} when one of them runs; null otherwise. */
  private static String python() {
    for (String candidate : List.of("python3", "python")) {
      try {
        Process p = new ProcessBuilder(candidate, "--version").redirectErrorStream(true).start();
        p.getInputStream().readAllBytes();
        if (p.waitFor(20, TimeUnit.SECONDS) && p.exitValue() == 0) {
          return candidate;
        }
      } catch (IOException e) {
        // not on the PATH
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        return null;
      }
    }
    return null;
  }
}
