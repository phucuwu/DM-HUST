package vn.edu.hust.dmhust.modules.application.infrastructure.persistence.adapter;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.application.application.port.read.AppealFileReadRepository;
import vn.edu.hust.dmhust.modules.application.application.port.read.AppealFileRow;

/** JDBC reads of {@code application_appeal_file}. */
@Repository
public class AppealFileReadRepositoryAdapter implements AppealFileReadRepository {

  private final JdbcOperations jdbc;

  public AppealFileReadRepositoryAdapter(JdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public List<AppealFileRow> files(UUID appealId) {
    return jdbc.query(
        "SELECT id, content_type, size_bytes, sha256, uploaded_at FROM application_appeal_file"
            + " WHERE appeal_id = ? ORDER BY id",
        (rs, n) ->
            new AppealFileRow(
                rs.getObject("id", UUID.class),
                rs.getString("content_type"),
                rs.getLong("size_bytes"),
                rs.getString("sha256"),
                rs.getTimestamp("uploaded_at").toInstant()),
        appealId);
  }

  @Override
  public Optional<Content> content(UUID appealId, UUID fileId) {
    return jdbc
        .query(
            "SELECT content_type, content FROM application_appeal_file"
                + " WHERE appeal_id = ? AND id = ?",
            (rs, n) -> new Content(rs.getString(1), rs.getBytes(2)),
            appealId,
            fileId)
        .stream()
        .findFirst();
  }
}
