package vn.edu.hust.dmhust.modules.student.infrastructure.persistence.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import vn.edu.hust.dmhust.modules.student.domain.ProfileInput;
import vn.edu.hust.dmhust.modules.student.domain.ProfileRow;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;

final class StudentRowMappers {

  static final String PROFILE_COLUMNS =
      "account_id, student_id, full_name, phone, faculty, academic_program, enrollment_status,"
          + " gender, profile_status, submitted_at, reviewed_at, reviewed_by, reviewed_by_role,"
          + " rejection_reason, version";

  static final RowMapper<ProfileRow> PROFILE_ROW =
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
              rs.getString("reviewed_by_role"),
              rs.getString("rejection_reason"),
              rs.getLong("version"));

  private StudentRowMappers() {}

  static Instant instant(ResultSet rs, String column) throws SQLException {
    Timestamp t = rs.getTimestamp(column);
    return t == null ? null : t.toInstant();
  }

  static OffsetDateTime atUtc(Instant instant) {
    return instant.atOffset(ZoneOffset.UTC);
  }
}
