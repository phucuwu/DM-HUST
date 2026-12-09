package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * The S1-F02 tables enforce the ERD v1 §7 constraints in the database itself (task T010). Every
 * case inserts through JDBC in a transaction that is rolled back, so the shared database stays
 * clean, and asserts the violated constraint by name.
 */
class IdentitySchemaIT extends PostgresIT {

  private static final Timestamp NOW = Timestamp.from(Instant.parse("2026-11-21T00:00:00Z"));

  // user_account ----------------------------------------------------------------------------------

  @Test
  @Tag("AC-S1-F02-006-04")
  @Tag("AC-S1-F02-010-02")
  @Tag("BR-AUTH-143")
  @Tag("BR-AUTH-144")
  @Tag("BR-AUTH-145")
  @Tag("BR-AUTH-146")
  void theLoginEmailIsUniqueCaseInsensitivelyOverAllAccountsInactiveIncluded() throws Exception {
    inRolledBackTransaction(c -> {
      UUID inactive = account(c, "a@x.com", "STUDENT", null);
      execute(
          c,
          "UPDATE user_account SET is_active = false, deactivated_at = now() WHERE id = '"
              + inactive
              + "'");
      assertViolation(() -> account(c, "A@X.COM", "STUDENT", null), "ux_user_account_login_email");
    });
  }

  @Test
  void staffAccountsHaveAFullNameAndStudentAccountsDoNot() throws Exception {
    inRolledBackTransaction(c -> {
      assertViolation(() -> account(c, unique(), "STAFF", null), "ck_user_account_full_name");
      assertViolation(
          () -> account(c, unique(), "STUDENT", "Nguyen Van A"), "ck_user_account_full_name");
      account(c, unique(), "STAFF", "Tran Thi B");
      account(c, unique(), "STUDENT", null);
    });
  }

  @Test
  void accountValuesStayInTheirAllowedRanges() throws Exception {
    inRolledBackTransaction(c -> {
      assertViolation(
          () -> account(c, unique(), "TEACHER", null), "ck_user_account_classification");
      UUID id = account(c, unique(), "STUDENT", null);
      assertViolation(
          () ->
              execute(c, "UPDATE user_account SET failed_login_count = -1 WHERE id = '" + id + "'"),
          "ck_user_account_failed_login_count");
      assertViolation(
          () -> execute(c, "UPDATE user_account SET is_active = false WHERE id = '" + id + "'"),
          "ck_user_account_deactivated");
      assertViolation(
          () ->
              execute(c, "UPDATE user_account SET deactivated_at = now() WHERE id = '" + id + "'"),
          "ck_user_account_deactivated");
    });
  }

  // role and account_role -------------------------------------------------------------------------

  @Test
  void theSixRolesExistWithTheirClassification() throws Exception {
    List<String> roles = new ArrayList<>();
    try (Connection c = connect();
        Statement s = c.createStatement();
        ResultSet r = s.executeQuery("SELECT code, classification FROM role ORDER BY code")) {
      while (r.next()) {
        roles.add(r.getString(1) + ":" + r.getString(2));
      }
    }
    assertThat(roles)
        .containsExactly(
            "ACCOMMODATION_STAFF:STAFF",
            "FINANCE_STAFF:STAFF",
            "HOUSING_MANAGER:STAFF",
            "MAINTENANCE_STAFF:STAFF",
            "STUDENT:STUDENT",
            "SYSTEM_ADMINISTRATOR:STAFF");
  }

  @Test
  @Tag("AC-S1-F02-006-01")
  @Tag("BR-AUTH-53")
  @Tag("BR-AUTH-55")
  @Tag("BR-AUTH-60")
  @Tag("BR-AUTH-61")
  void theDatabaseRefusesAStaffRoleOnAStudentAndTheStudentRoleOnStaff() throws Exception {
    inRolledBackTransaction(c -> {
      UUID student = account(c, unique(), "STUDENT", null);
      UUID staff = account(c, unique(), "STAFF", "Le Van C");
      // A staff role cannot be granted to a student, whichever classification is claimed.
      assertViolation(
          () -> grant(c, student, "HOUSING_MANAGER", "STUDENT"), "fk_account_role_role");
      assertViolation(
          () -> grant(c, student, "HOUSING_MANAGER", "STAFF"), "fk_account_role_account");
      // And the student role cannot be granted to staff.
      assertViolation(() -> grant(c, staff, "STUDENT", "STAFF"), "fk_account_role_role");
      assertViolation(() -> grant(c, staff, "STUDENT", "STUDENT"), "fk_account_role_account");
      // The matching grants are accepted.
      grant(c, student, "STUDENT", "STUDENT");
      grant(c, staff, "HOUSING_MANAGER", "STAFF");
    });
  }

  @Test
  @Tag("AC-S1-F02-006-02")
  @Tag("BR-AUTH-51")
  void aRoleCannotBeHeldTwice() throws Exception {
    inRolledBackTransaction(c -> {
      UUID staff = account(c, unique(), "STAFF", "Pham Thi D");
      grant(c, staff, "SYSTEM_ADMINISTRATOR", "STAFF");
      assertViolation(() -> grant(c, staff, "SYSTEM_ADMINISTRATOR", "STAFF"), "pk_account_role");
    });
  }

  // sessions, refresh tokens, bootstrap -----------------------------------------------------------

  @Test
  void sessionsAndRefreshTokensHaveNoVersionAndOnlyKnownRevocationReasons() throws Exception {
    assertThat(columns("dms_session")).doesNotContain("version");
    assertThat(columns("refresh_token")).doesNotContain("version");
    inRolledBackTransaction(c -> {
      UUID account = account(c, unique(), "STUDENT", null);
      UUID session = UUID.randomUUID();
      execute(
          c,
          "INSERT INTO dms_session (id, account_id, created_at, last_activity_at) VALUES ('"
              + session
              + "', '"
              + account
              + "', now(), now())");
      assertViolation(
          () ->
              execute(
                  c,
                  "UPDATE dms_session SET revoked_at = now(), revocation_reason = 'BORED' WHERE id = '"
                      + session
                      + "'"),
          "ck_dms_session_revocation_reason");
      String hash = "a".repeat(64);
      execute(c, refreshToken(session, hash));
      assertViolation(() -> execute(c, refreshToken(session, hash)), "uq_refresh_token_hash");
    });
  }

  @Test
  void bootstrapHasASingleKey() throws Exception {
    inRolledBackTransaction(c -> {
      UUID admin = account(c, unique(), "STAFF", "Admin");
      assertViolation(
          () ->
              execute(
                  c,
                  "INSERT INTO system_bootstrap (bootstrap_key, account_id, completed_at)"
                      + " VALUES ('SECOND_ADMIN', '"
                      + admin
                      + "', now())"),
          "ck_system_bootstrap_key");
    });
  }

  // student ---------------------------------------------------------------------------------------

  @Test
  @Tag("AC-S1-F02-013-03")
  @Tag("BR-AUTH-142")
  void aStudentIdIsReservedOnlyByPendingAndApprovedProfiles() throws Exception {
    inRolledBackTransaction(c -> {
      String studentId = "2026" + (int) (Math.random() * 1_000_000);
      UUID rejected = account(c, unique(), "STUDENT", null);
      profile(c, rejected, studentId, "REJECTED", "Wrong documents");
      UUID pending = account(c, unique(), "STUDENT", null);
      profile(c, pending, studentId, "PENDING", null);
      UUID other = account(c, unique(), "STUDENT", null);
      assertViolation(
          () -> profile(c, other, studentId, "PENDING", null), "ux_student_student_id_reserved");
    });
  }

  @Test
  void aRejectionReasonExistsExactlyForRejectedProfilesAndReviewsAreRecorded() throws Exception {
    inRolledBackTransaction(c -> {
      assertViolation(
          () -> profile(c, account(c, unique(), "STUDENT", null), "S1", "REJECTED", null),
          "ck_student_rejection_reason");
      assertViolation(
          () -> profile(c, account(c, unique(), "STUDENT", null), "S2", "PENDING", "why"),
          "ck_student_rejection_reason");
      UUID approved = account(c, unique(), "STUDENT", null);
      assertViolation(
          () ->
              execute(
                  c,
                  "INSERT INTO student (account_id, classification, student_id, full_name,"
                      + " profile_status, submitted_at, created_at, updated_at, version) VALUES ('"
                      + approved
                      + "', 'STUDENT', 'S3', 'Hoang Van E', 'APPROVED', now(), now(), now(), 0)"),
          "ck_student_reviewed");
    });
  }

  @Test
  void aProfileExistsOnlyOnAStudentAccount() throws Exception {
    inRolledBackTransaction(c -> {
      UUID staff = account(c, unique(), "STAFF", "Vu Thi F");
      assertViolation(
          () ->
              execute(
                  c,
                  "INSERT INTO student (account_id, classification, student_id, full_name,"
                      + " profile_status, submitted_at, created_at, updated_at, version) VALUES ('"
                      + staff
                      + "', 'STAFF', 'S4', 'Vu Thi F', 'PENDING', now(), now(), now(), 0)"),
          "ck_student_classification");
      assertViolation(() -> profile(c, staff, "S5", "PENDING", null), "fk_student_account");
    });
  }

  @Test
  void profileValuesStayInTheirAllowedLists() throws Exception {
    inRolledBackTransaction(c -> {
      UUID id = account(c, unique(), "STUDENT", null);
      profile(c, id, "S6", "PENDING", null);
      assertViolation(
          () -> execute(c, "UPDATE student SET gender = 'UNKNOWN' WHERE account_id = '" + id + "'"),
          "ck_student_gender");
      assertViolation(
          () ->
              execute(
                  c,
                  "UPDATE student SET enrollment_status = 'PAUSED' WHERE account_id = '"
                      + id
                      + "'"),
          "ck_student_enrollment_status");
      assertViolation(
          () ->
              execute(
                  c,
                  "UPDATE student SET profile_status = 'ARCHIVED' WHERE account_id = '" + id + "'"),
          "ck_student_profile_status");
    });
  }

  // helpers ---------------------------------------------------------------------------------------

  interface SqlWork {
    void run(Connection c) throws Exception;
  }

  interface SqlAction {
    void run() throws Exception;
  }

  private static Connection connect() throws SQLException {
    return SharedPostgres.connect(SharedPostgres.CONTAINER.getJdbcUrl());
  }

  private static void inRolledBackTransaction(SqlWork work) throws Exception {
    try (Connection c = connect()) {
      c.setAutoCommit(false);
      CURRENT.set(c);
      try {
        work.run(c);
      } finally {
        c.rollback();
        CURRENT.remove();
      }
    }
  }

  /** Asserts the statement fails on {@code constraint}, inside a savepoint so the test goes on. */
  private static void assertViolation(SqlAction action, String constraint) {
    assertThatThrownBy(
            () -> {
              Connection c = CURRENT.get();
              var savepoint = c.setSavepoint();
              try {
                action.run();
              } finally {
                c.rollback(savepoint);
              }
            })
        .as("expected violation of %s", constraint)
        .hasMessageContaining(constraint);
  }

  private static final ThreadLocal<Connection> CURRENT = new ThreadLocal<>();

  private static void execute(Connection c, String sql) throws SQLException {
    CURRENT.set(c);
    try (Statement s = c.createStatement()) {
      s.execute(sql);
    }
  }

  private static UUID account(Connection c, String email, String classification, String fullName)
      throws SQLException {
    CURRENT.set(c);
    UUID id = UUID.randomUUID();
    try (PreparedStatement p =
        c.prepareStatement(
            "INSERT INTO user_account (id, login_email, classification, full_name, password_hash,"
                + " created_at, updated_at, version) VALUES (?, ?, ?, ?, '{argon2}x', ?, ?, 0)")) {
      p.setObject(1, id);
      p.setString(2, email);
      p.setString(3, classification);
      p.setString(4, fullName);
      p.setTimestamp(5, NOW);
      p.setTimestamp(6, NOW);
      p.executeUpdate();
    }
    return id;
  }

  private static void grant(Connection c, UUID account, String role, String classification)
      throws SQLException {
    execute(
        c,
        "INSERT INTO account_role (account_id, role_code, classification, assigned_at) VALUES ('"
            + account
            + "', '"
            + role
            + "', '"
            + classification
            + "', now())");
  }

  private static void profile(
      Connection c, UUID account, String studentId, String status, String rejectionReason)
      throws SQLException {
    boolean reviewed = !status.equals("PENDING");
    UUID reviewer = reviewed ? account(c, unique(), "STAFF", "Reviewer") : null;
    execute(
        c,
        "INSERT INTO student (account_id, classification, student_id, full_name, profile_status,"
            + " submitted_at, reviewed_at, reviewed_by, reviewed_by_role, rejection_reason, created_at,"
            + " updated_at, version) VALUES ('"
            + account
            + "', 'STUDENT', '"
            + studentId
            + "', 'Student Name', '"
            + status
            + "', now(), "
            + (reviewed ? "now()" : "NULL")
            + ", "
            + (reviewed ? "'" + reviewer + "', 'ACCOMMODATION_STAFF'" : "NULL, NULL")
            + ", "
            + (rejectionReason == null ? "NULL" : "'" + rejectionReason + "'")
            + ", now(), now(), 0)");
  }

  private static String refreshToken(UUID session, String hash) {
    return "INSERT INTO refresh_token (id, session_id, token_hash, issued_at) VALUES ('"
        + UUID.randomUUID()
        + "', '"
        + session
        + "', '"
        + hash
        + "', now())";
  }

  private static List<String> columns(String table) throws SQLException {
    List<String> names = new ArrayList<>();
    try (Connection c = connect();
        PreparedStatement p =
            c.prepareStatement(
                "SELECT column_name FROM information_schema.columns WHERE table_name = ?")) {
      p.setString(1, table);
      try (ResultSet r = p.executeQuery()) {
        while (r.next()) {
          names.add(r.getString(1));
        }
      }
    }
    assertThat(names).as("table %s exists", table).isNotEmpty();
    return names;
  }

  private static String unique() {
    return UUID.randomUUID() + "@example.test";
  }
}
