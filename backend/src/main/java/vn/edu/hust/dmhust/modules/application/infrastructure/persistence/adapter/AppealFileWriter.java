package vn.edu.hust.dmhust.modules.application.infrastructure.persistence.adapter;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.util.HexFormat;
import org.springframework.jdbc.core.JdbcOperations;
import vn.edu.hust.dmhust.modules.application.domain.Appeal;
import vn.edu.hust.dmhust.modules.application.domain.AppealFile;

/** Sends appeal files to the database a block at a time, never a whole file in memory. */
final class AppealFileWriter {

  private final JdbcOperations jdbc;

  AppealFileWriter(JdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  /**
   * Stores one file. The file was checked in an earlier read, so the bytes sent here are hashed
   * again: a file that changed in between fails the transaction instead of being stored.
   */
  // TRACE: US-S2-F13-008 AC-S2-F13-008-02
  void store(Appeal appeal, AppealFile file) {
    MessageDigest sent = AppealFile.digest();
    try (InputStream content = new DigestInputStream(file.source().open(), sent)) {
      jdbc.update(
          "INSERT INTO application_appeal_file (id, appeal_id, content, content_type, size_bytes,"
              + " sha256, uploaded_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
          ps -> {
            ps.setObject(1, file.id());
            ps.setObject(2, appeal.id());
            ps.setBinaryStream(3, content, file.sizeBytes());
            ps.setString(4, file.contentType());
            ps.setInt(5, file.sizeBytes());
            ps.setString(6, file.sha256());
            ps.setTimestamp(7, Timestamp.from(appeal.filedAt()));
          });
      if (content.read() >= 0 || !HexFormat.of().formatHex(sent.digest()).equals(file.sha256())) {
        throw new IllegalStateException("appeal file " + file.id() + " changed while being stored");
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
