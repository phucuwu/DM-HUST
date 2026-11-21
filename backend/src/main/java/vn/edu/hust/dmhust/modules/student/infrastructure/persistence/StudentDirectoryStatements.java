package vn.edu.hust.dmhust.modules.student.infrastructure.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.student.domain.AccentFolding;
import vn.edu.hust.dmhust.modules.student.domain.ProfileInput;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;
import vn.edu.hust.dmhust.modules.student.domain.StudentSearchCriteria;
import vn.edu.hust.dmhust.modules.student.infrastructure.persistence.StudentStatements.ProfileRow;

/**
 * Staff reads of students: one account, and the search (research R2, R6). Both join {@code student}
 * to identity's published view {@code account_directory} for the email and the account state
 * (10-approval-record.md K-2); no other identity relation is read. Only Student-classified accounts
 * are ever returned.
 */
// TRACE: US-S1-F03-003 AC-S1-F03-003-01 AC-S1-F03-003-04 AC-S1-F03-003-05 AC-S1-F03-003-07
// TRACE: US-S1-F03-005 AC-S1-F03-005-03 AC-S1-F03-005-05
@Repository
public class StudentDirectoryStatements {

  /**
   * A Student account with its email, state and profile; {@code profile} is null until submitted.
   */
  public record DirectoryRow(UUID accountId, String email, boolean active, ProfileRow profile) {}

  private static final String SELECT =
      "SELECT d.account_id, d.login_email, d.is_active, s.student_id, s.full_name, s.phone,"
          + " s.faculty, s.academic_program, s.enrollment_status, s.gender, s.profile_status,"
          + " s.submitted_at, s.reviewed_at, s.reviewed_by, s.rejection_reason, s.version";

  private static final RowMapper<DirectoryRow> ROW =
      (rs, i) -> {
        UUID id = rs.getObject("account_id", UUID.class);
        String status = rs.getString("profile_status");
        ProfileRow profile =
            status == null
                ? null
                : new ProfileRow(
                    id,
                    new ProfileInput(
                        rs.getString("student_id"),
                        rs.getString("full_name"),
                        rs.getString("phone"),
                        rs.getString("faculty"),
                        rs.getString("academic_program"),
                        rs.getString("enrollment_status"),
                        rs.getString("gender")),
                    ProfileStatus.valueOf(status),
                    instant(rs, "submitted_at"),
                    instant(rs, "reviewed_at"),
                    rs.getObject("reviewed_by", UUID.class),
                    rs.getString("rejection_reason"),
                    rs.getLong("version"));
        return new DirectoryRow(
            id, rs.getString("login_email"), rs.getBoolean("is_active"), profile);
      };

  private final NamedParameterJdbcTemplate jdbc;

  public StudentDirectoryStatements(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /** The Student account {@code accountId}, submitted or not; empty for any other id. */
  // TRACE: US-S1-F03-005 AC-S1-F03-005-03 AC-S1-F03-005-05
  public Optional<DirectoryRow> find(UUID accountId) {
    return jdbc
        .query(
            SELECT
                + " FROM account_directory d LEFT JOIN student s ON s.account_id = d.account_id"
                + " WHERE d.account_id = :id AND d.classification = 'STUDENT'",
            Map.of("id", accountId),
            ROW)
        .stream()
        .findFirst();
  }

  /** One page of submitted profiles matching {@code criteria}, in the given states only. */
  // TRACE: US-S1-F03-003 AC-S1-F03-003-01 AC-S1-F03-003-04 AC-S1-F03-003-07
  public List<DirectoryRow> search(StudentSearchCriteria criteria, Set<ProfileStatus> states) {
    MapSqlParameterSource params = new MapSqlParameterSource();
    String where = where(criteria, states, params);
    String direction = criteria.descending() ? " DESC" : " ASC";
    String order =
        switch (criteria.sortKey()) {
          case "fullName" -> "s.full_name_search" + direction + ", s.full_name" + direction;
          case "submittedAt" -> "s.submitted_at" + direction;
          default -> "s.student_id" + direction;
        };
    params.addValue("limit", criteria.size());
    params.addValue("offset", (long) criteria.page() * criteria.size());
    return jdbc.query(
        SELECT
            + " FROM student s JOIN account_directory d ON d.account_id = s.account_id"
            + where
            + " ORDER BY "
            + order
            + ", s.account_id LIMIT :limit OFFSET :offset",
        params,
        ROW);
  }

  public long count(StudentSearchCriteria criteria, Set<ProfileStatus> states) {
    MapSqlParameterSource params = new MapSqlParameterSource();
    Long n =
        jdbc.queryForObject(
            "SELECT count(*) FROM student s JOIN account_directory d ON d.account_id = s.account_id"
                + where(criteria, states, params),
            params,
            Long.class);
    return n == null ? 0 : n;
  }

  private static String where(
      StudentSearchCriteria c, Set<ProfileStatus> states, MapSqlParameterSource params) {
    List<String> clauses = new ArrayList<>();
    clauses.add("d.classification = 'STUDENT'");
    List<String> visible = states.stream().map(Enum::name).toList();
    List<String> statuses =
        c.profileStatuses().isEmpty()
            ? visible
            : c.profileStatuses().stream().filter(visible::contains).toList();
    if (statuses.isEmpty()) {
      clauses.add("false");
    } else {
      clauses.add("s.profile_status IN (:statuses)");
      params.addValue("statuses", statuses);
    }
    List<Boolean> active =
        c.accountStatuses().stream().map(status -> status.equals("ACTIVE")).distinct().toList();
    clauses.add("d.is_active IN (:active)");
    params.addValue("active", active);
    if (c.studentId() != null) {
      clauses.add("lower(s.student_id) LIKE :studentId ESCAPE '\\'");
      params.addValue("studentId", literal(c.studentId().toLowerCase(Locale.ROOT)) + "%");
    }
    if (c.name() != null) {
      clauses.add("s.full_name_search LIKE :name ESCAPE '\\'");
      params.addValue("name", "%" + literal(AccentFolding.fold(c.name())) + "%");
    }
    if (c.email() != null) {
      clauses.add("lower(d.login_email) LIKE :email ESCAPE '\\'");
      params.addValue("email", "%" + literal(c.email().toLowerCase(Locale.ROOT)) + "%");
    }
    if (c.phone() != null) {
      clauses.add("lower(s.phone) LIKE :phone ESCAPE '\\'");
      params.addValue("phone", "%" + literal(c.phone().toLowerCase(Locale.ROOT)) + "%");
    }
    anyOf(clauses, params, "lower(s.faculty)", "faculties", lower(c.faculties()));
    anyOf(clauses, params, "lower(s.academic_program)", "programs", lower(c.programs()));
    anyOf(clauses, params, "s.enrollment_status", "enrollment", c.enrollmentStatuses());
    anyOf(clauses, params, "s.gender", "genders", c.genders());
    return " WHERE " + String.join(" AND ", clauses);
  }

  private static void anyOf(
      List<String> clauses,
      MapSqlParameterSource params,
      String column,
      String name,
      List<String> values) {
    if (!values.isEmpty()) {
      clauses.add(column + " IN (:" + name + ")");
      params.addValue(name, values);
    }
  }

  private static List<String> lower(List<String> values) {
    return values.stream().map(v -> v.toLowerCase(Locale.ROOT)).toList();
  }

  /** {@code text} with the LIKE wildcards escaped, so it is matched literally. */
  static String literal(String text) {
    return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }

  private static Instant instant(ResultSet rs, String column) throws SQLException {
    Timestamp t = rs.getTimestamp(column);
    return t == null ? null : t.toInstant();
  }
}
