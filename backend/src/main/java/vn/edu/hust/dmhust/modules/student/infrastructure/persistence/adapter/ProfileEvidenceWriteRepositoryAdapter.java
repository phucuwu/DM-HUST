package vn.edu.hust.dmhust.modules.student.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.ProfileEvidenceWriteRepository;

/** JDBC adapter for supporting-file versions (S2-F12 slice S9). */
// TRACE: US-S2-F12-010 AC-S2-F12-010-01
@Repository
public class ProfileEvidenceWriteRepositoryAdapter implements ProfileEvidenceWriteRepository {

  private final NamedParameterJdbcOperations jdbc;

  public ProfileEvidenceWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public StoredTotals storedTotals(UUID accountId) {
    return jdbc.queryForObject(
        "SELECT count(*) AS versions, COALESCE(sum(size_bytes), 0) AS bytes"
            + " FROM profile_evidence_file WHERE account_id = :id",
        new MapSqlParameterSource("id", accountId),
        (rs, i) -> new StoredTotals(rs.getInt("versions"), rs.getLong("bytes")));
  }

  @Override
  public boolean lockStudent(UUID accountId) {
    return !jdbc.queryForList(
            "SELECT account_id FROM student WHERE account_id = :id FOR UPDATE",
            new MapSqlParameterSource("id", accountId),
            UUID.class)
        .isEmpty();
  }

  @Override
  public Optional<CurrentVersion> current(UUID accountId, String slot) {
    return jdbc
        .query(
            "SELECT id, version FROM profile_evidence_file WHERE account_id = :id AND slot = :slot"
                + " AND superseded_at IS NULL AND removed_at IS NULL",
            new MapSqlParameterSource("id", accountId).addValue("slot", slot),
            (rs, i) -> new CurrentVersion(rs.getObject("id", UUID.class), rs.getInt("version")))
        .stream()
        .findFirst();
  }

  @Override
  public int lastVersion(UUID accountId, String slot) {
    Integer last =
        jdbc.queryForObject(
            "SELECT coalesce(max(version), 0) FROM profile_evidence_file"
                + " WHERE account_id = :id AND slot = :slot",
            new MapSqlParameterSource("id", accountId).addValue("slot", slot),
            Integer.class);
    return last == null ? 0 : last;
  }

  @Override
  public void store(
      UUID fileId,
      UUID accountId,
      String slot,
      int version,
      String contentType,
      byte[] content,
      String sha256,
      Instant at) {
    jdbc.update(
        "INSERT INTO profile_evidence_file (id, account_id, slot, version, content, content_type,"
            + " size_bytes, sha256, uploaded_at) VALUES (:id, :account, :slot, :version, :content,"
            + " :type, :size, :sha256, :at)",
        new MapSqlParameterSource()
            .addValue("id", fileId)
            .addValue("account", accountId)
            .addValue("slot", slot)
            .addValue("version", version)
            .addValue("content", content)
            .addValue("type", contentType)
            .addValue("size", content.length)
            .addValue("sha256", sha256)
            .addValue("at", Timestamp.from(at)));
  }

  @Override
  public void supersede(UUID fileId, Instant at) {
    end("superseded_at", fileId, at);
  }

  @Override
  public void retire(UUID fileId, Instant at) {
    end("removed_at", fileId, at);
  }

  private void end(String column, UUID fileId, Instant at) {
    int ended =
        jdbc.update(
            "UPDATE profile_evidence_file SET "
                + column
                + " = :at WHERE id = :id AND superseded_at IS NULL AND removed_at IS NULL",
            new MapSqlParameterSource("id", fileId).addValue("at", Timestamp.from(at)));
    if (ended != 1) {
      throw new IllegalStateException("evidence version " + fileId + " is not current");
    }
  }
}
