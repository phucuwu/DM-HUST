package vn.edu.hust.dmhust.modules.student.infrastructure.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.student.application.port.read.StudentProfileReadRepository;
import vn.edu.hust.dmhust.modules.student.domain.AccentFolding;
import vn.edu.hust.dmhust.modules.student.domain.ProfileInput;
import vn.edu.hust.dmhust.modules.student.domain.ProfileRow;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.StudentProfileWriteRepository;

/**
 * The {@code student} statements (ERD v1 Ã‚Â§7; research B10). Every change locks or conditions on
 * the row and increments {@code version}, the review token, so a review of a stale version is
 * refused.
 */
// TRACE: US-S1-F02-013 AC-S1-F02-013-02 AC-S1-F02-013-03 AC-S1-F02-013-09
@Repository
public class StudentStatements
    implements StudentProfileReadRepository, StudentProfileWriteRepository {

  /** The partial unique index reserving a Student ID for PENDING and APPROVED profiles. */
  public static final String STUDENT_ID_INDEX = "ux_student_student_id_reserved";

  /** The primary key: one profile per account. */
  public static final String PRIMARY_KEY = "pk_student";

  private static final String COLUMNS =
      "account_id, student_id, full_name, phone, faculty, academic_program, enrollment_status,"
          + " gender, profile_status, submitted_at, reviewed_at, reviewed_by, rejection_reason,"
          + " version";

  private static final RowMapper<ProfileRow> ROW =
      (rs, i) ->
          new ProfileRow(
              rs.getObject("account_id", UUID.class),
              new ProfileInput(
                  rs.getString("student_id"),
                  rs.getString("full_name"),
                  rs.getString("phone"),
                  rs.getString("faculty"),
                  rs.getString("academic_program"),
                  rs.getString("enrollment_status"),
                  rs.getString("gender")),
              ProfileStatus.valueOf(rs.getString("profile_status")),
              instant(rs, "submitted_at"),
              instant(rs, "reviewed_at"),
              rs.getObject("reviewed_by", UUID.class),
              rs.getString("rejection_reason"),
              rs.getLong("version"));

  private static final String ACTIVE_ACCOUNT =
      "EXISTS (SELECT 1 FROM account_directory d WHERE d.account_id = student.account_id"
          + " AND d.is_active)";

  /** The columns an administrator correction may write, by API field name. */
  private static final Map<String, String> CORRECTABLE =
      Map.of(
          "fullName", "full_name",
          "faculty", "faculty",
          "academicProgram", "academic_program",
          "enrollmentStatus", "enrollment_status",
          "gender", "gender");

  private final NamedParameterJdbcTemplate jdbc;

  public StudentStatements(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public Optional<ProfileRow> find(UUID accountId) {
    return one("SELECT " + COLUMNS + " FROM student WHERE account_id = :id", accountId);
  }

  /** Reads and locks the profile until the end of the transaction. */
  public Optional<ProfileRow> lock(UUID accountId) {
    return one("SELECT " + COLUMNS + " FROM student WHERE account_id = :id FOR UPDATE", accountId);
  }

  public Optional<ProfileStatus> statusOf(UUID accountId) {
    return jdbc
        .query(
            "SELECT profile_status FROM student WHERE account_id = :id",
            Map.of("id", accountId),
            (rs, i) -> ProfileStatus.valueOf(rs.getString(1)))
        .stream()
        .findFirst();
  }

  /** A first submission: PENDING, version 0. */
  // TRACE: US-S1-F02-013 AC-S1-F02-013-03
  public void insertPending(UUID accountId, ProfileInput in, String fullNameSearch, Instant now) {
    try {
      jdbc.update(
          "INSERT INTO student (account_id, student_id, full_name, full_name_search, phone,"
              + " faculty, academic_program, enrollment_status, gender, profile_status,"
              + " submitted_at, created_at, created_by, updated_at, updated_by, version) VALUES"
              + " (:id, :studentId, :fullName, :search, :phone, :faculty, :program, :enrollment,"
              + " :gender, 'PENDING', :now, :now, :id, :now, :id, 0)",
          fields(accountId, in, fullNameSearch, now));
    } catch (DataIntegrityViolationException e) {
      throw StudentConstraintTranslator.translateProfileWrite(e);
    }
  }

  /** A resubmission: every field replaced, PENDING again, review cleared. */
  public void resubmit(UUID accountId, ProfileInput in, String fullNameSearch, Instant now) {
    try {
      jdbc.update(
          "UPDATE student SET student_id = :studentId, full_name = :fullName,"
              + " full_name_search = :search, phone = :phone, faculty = :faculty,"
              + " academic_program = :program, enrollment_status = :enrollment, gender = :gender,"
              + " profile_status = 'PENDING', submitted_at = :now, reviewed_at = NULL,"
              + " reviewed_by = NULL, rejection_reason = NULL, updated_at = :now, updated_by = :id,"
              + " version = version + 1 WHERE account_id = :id",
          fields(accountId, in, fullNameSearch, now));
    } catch (DataIntegrityViolationException e) {
      throw StudentConstraintTranslator.translateProfileWrite(e);
    }
  }

  /** After approval: the phone alone. */
  public void updatePhone(UUID accountId, String phone, Instant now) {
    jdbc.update(
        "UPDATE student SET phone = :phone, updated_at = :now, updated_by = :id,"
            + " version = version + 1 WHERE account_id = :id",
        new MapSqlParameterSource()
            .addValue("id", accountId)
            .addValue("phone", phone)
            .addValue("now", at(now)));
  }

  /** Reads the profile and holds a share lock on it until the end of the transaction. */
  public Optional<ProfileRow> lockShared(UUID accountId) {
    return one("SELECT " + COLUMNS + " FROM student WHERE account_id = :id FOR SHARE", accountId);
  }

  /**
   * An administrator correction of a profile already locked by the caller (US-S1-F03-002): the
   * given columns only, keyed by API field name, with the search form of the full name recomputed.
   * The Student ID, phone and profile state are never written here.
   */
  // TRACE: US-S1-F03-002 AC-S1-F03-002-03 AC-S1-F03-002-05 AC-S1-F03-002-10
  public void correct(UUID accountId, Map<String, String> fields, UUID admin, Instant now) {
    MapSqlParameterSource params =
        new MapSqlParameterSource()
            .addValue("id", accountId)
            .addValue("admin", admin)
            .addValue("now", at(now));
    StringBuilder set = new StringBuilder();
    fields.forEach((field, value) -> {
      String column = CORRECTABLE.get(field);
      if (column == null) {
        throw new IllegalArgumentException("Not correctable: " + field);
      }
      set.append(column).append(" = :").append(column).append(", ");
      params.addValue(column, value);
      if (column.equals("full_name")) {
        set.append("full_name_search = :full_name_search, ");
        params.addValue("full_name_search", AccentFolding.fold(value));
      }
    });
    jdbc.update(
        "UPDATE student SET "
            + set
            + "updated_at = :now, updated_by = :admin, version = version + 1"
            + " WHERE account_id = :id",
        params);
  }

  /** Records that the student opened their change history (research R8). */
  // TRACE: US-S1-F03-010 AC-S1-F03-010-02
  public void markHistoryViewed(UUID accountId, Instant now) {
    jdbc.update(
        "UPDATE student SET history_last_viewed_at = :now WHERE account_id = :id",
        new MapSqlParameterSource().addValue("id", accountId).addValue("now", at(now)));
  }

  /** When the student last opened their change history; empty if never or no profile. */
  public Optional<Instant> historyLastViewedAt(UUID accountId) {
    return jdbc
        .query(
            "SELECT history_last_viewed_at FROM student WHERE account_id = :id",
            Map.of("id", accountId),
            (rs, i) -> instant(rs, "history_last_viewed_at"))
        .stream()
        .filter(java.util.Objects::nonNull)
        .findFirst();
  }

  /** Records a review decision on a profile already locked by the caller. */
  public void review(
      UUID accountId, ProfileStatus decision, UUID reviewer, String reason, Instant now) {
    jdbc.update(
        "UPDATE student SET profile_status = :status, reviewed_at = :now, reviewed_by = :reviewer,"
            + " rejection_reason = :reason, updated_at = :now, updated_by = :reviewer,"
            + " version = version + 1 WHERE account_id = :id",
        new MapSqlParameterSource()
            .addValue("id", accountId)
            .addValue("status", decision.name())
            .addValue("reviewer", reviewer)
            .addValue("reason", reason)
            .addValue("now", at(now)));
  }

  /**
   * PENDING profiles of Active accounts, oldest submission first, account id as tie-breaker. An
   * archived (Inactive) student's profile leaves the queue and returns unchanged on reactivation
   * (S1-F02 T098; AC-S1-F03-004-08, approved D-1d). The account state comes from identity's
   * published view {@code account_directory} (10-approval-record.md K-2).
   */
  // TRACE: US-S1-F03-004 AC-S1-F03-004-08
  public List<ProfileRow> pending(int page, int size) {
    return jdbc.query(
        "SELECT "
            + COLUMNS
            + " FROM student WHERE profile_status = 'PENDING' AND "
            + ACTIVE_ACCOUNT
            + " ORDER BY submitted_at, account_id LIMIT :limit OFFSET :offset",
        new MapSqlParameterSource().addValue("limit", size).addValue("offset", (long) page * size),
        ROW);
  }

  public long countPending() {
    Long n =
        jdbc.queryForObject(
            "SELECT count(*) FROM student WHERE profile_status = 'PENDING' AND " + ACTIVE_ACCOUNT,
            Map.of(),
            Long.class);
    return n == null ? 0 : n;
  }

  private Optional<ProfileRow> one(String sql, UUID accountId) {
    return jdbc.query(sql, Map.of("id", accountId), ROW).stream().findFirst();
  }

  private static MapSqlParameterSource fields(
      UUID accountId, ProfileInput in, String fullNameSearch, Instant now) {
    return new MapSqlParameterSource()
        .addValue("id", accountId)
        .addValue("studentId", in.studentId())
        .addValue("fullName", in.fullName())
        .addValue("search", fullNameSearch)
        .addValue("phone", in.phone())
        .addValue("faculty", in.faculty())
        .addValue("program", in.academicProgram())
        .addValue("enrollment", in.enrollmentStatus())
        .addValue("gender", in.gender())
        .addValue("now", at(now));
  }

  private static Instant instant(ResultSet rs, String column) throws SQLException {
    Timestamp t = rs.getTimestamp(column);
    return t == null ? null : t.toInstant();
  }

  private static OffsetDateTime at(Instant instant) {
    return instant.atOffset(ZoneOffset.UTC);
  }
}
