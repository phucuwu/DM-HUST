package vn.edu.hust.dmhust.modules.student.infrastructure.persistence.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.student.application.port.read.EvidenceContentRow;
import vn.edu.hust.dmhust.modules.student.application.port.read.EvidenceRow;
import vn.edu.hust.dmhust.modules.student.application.port.read.ProfileEvidenceReadRepository;

/** JDBC adapter for supporting-file reads (S2-F12 slice S9, contract C-02). */
// TRACE: US-S2-F12-010 AC-S2-F12-010-01 AC-S2-F12-010-02 AC-S2-F12-010-03
@Repository
public class ProfileEvidenceReadRepositoryAdapter implements ProfileEvidenceReadRepository {

  private static final String COLUMNS =
      "SELECT id, slot, version, content_type, size_bytes, sha256, uploaded_at, superseded_at,"
          + " removed_at FROM profile_evidence_file WHERE account_id = :id";

  private final NamedParameterJdbcOperations jdbc;

  public ProfileEvidenceReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public List<EvidenceRow> current(UUID accountId) {
    return jdbc.query(
        COLUMNS + " AND superseded_at IS NULL AND removed_at IS NULL ORDER BY slot",
        new MapSqlParameterSource("id", accountId),
        (rs, i) -> row(rs));
  }

  @Override
  public List<EvidenceRow> history(UUID accountId) {
    return jdbc.query(
        COLUMNS + " ORDER BY slot, version",
        new MapSqlParameterSource("id", accountId),
        (rs, i) -> row(rs));
  }

  @Override
  public void lockStudentForShare(UUID accountId) {
    jdbc.queryForList(
        "SELECT account_id FROM student WHERE account_id = :id FOR SHARE",
        new MapSqlParameterSource("id", accountId),
        UUID.class);
  }

  @Override
  public List<EvidenceRow> asOf(UUID accountId, Instant at) {
    return jdbc.query(
        COLUMNS
            + " AND uploaded_at <= :at"
            + " AND (superseded_at IS NULL OR superseded_at > :at)"
            + " AND (removed_at IS NULL OR removed_at > :at) ORDER BY slot",
        new MapSqlParameterSource("id", accountId).addValue("at", Timestamp.from(at)),
        (rs, i) -> row(rs));
  }

  @Override
  public Optional<EvidenceContentRow> content(UUID accountId, UUID fileId) {
    return jdbc
        .query(
            "SELECT id, content_type, content FROM profile_evidence_file"
                + " WHERE account_id = :id AND id = :file",
            new MapSqlParameterSource("id", accountId).addValue("file", fileId),
            (rs, i) ->
                new EvidenceContentRow(
                    rs.getObject("id", UUID.class),
                    rs.getString("content_type"),
                    rs.getBytes("content")))
        .stream()
        .findFirst();
  }

  private static EvidenceRow row(ResultSet rs) throws SQLException {
    return new EvidenceRow(
        rs.getObject("id", UUID.class),
        rs.getString("slot"),
        rs.getInt("version"),
        rs.getString("content_type"),
        rs.getLong("size_bytes"),
        rs.getString("sha256"),
        instant(rs, "uploaded_at"),
        instant(rs, "superseded_at"),
        instant(rs, "removed_at"));
  }

  private static Instant instant(ResultSet rs, String column) throws SQLException {
    Timestamp t = rs.getTimestamp(column);
    return t == null ? null : t.toInstant();
  }
}
