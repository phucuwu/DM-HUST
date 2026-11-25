package vn.edu.hust.dmhust.modules.student.infrastructure.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.student.application.port.read.CorrectionRequestReadRepository;
import vn.edu.hust.dmhust.modules.student.application.port.read.RequestRow;
import vn.edu.hust.dmhust.modules.student.domain.CorrectionRequestStatus;
import vn.edu.hust.dmhust.modules.student.domain.LockedCorrectionRequest;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.CorrectionRequestWriteRepository;

/**
 * The {@code profile_correction_request} statements (ERD v1 revision 4; data-model.md). The partial
 * unique index {@link #OPEN_INDEX} admits one OPEN request per student, so two parallel submissions
 * cannot both be stored. A decision is a conditional update of an OPEN row the caller has locked;
 * rows are never deleted.
 */
// TRACE: US-S1-F03-008 AC-S1-F03-008-01 AC-S1-F03-008-03 AC-S1-F03-008-05 AC-S1-F03-008-10
@Repository
public class CorrectionRequestStatements
    implements CorrectionRequestReadRepository, CorrectionRequestWriteRepository {

  /** The partial unique index: at most one OPEN request per student. */
  public static final String OPEN_INDEX = "ux_profile_correction_request_open";

  private static final TypeReference<LinkedHashMap<String, String>> CHANGES =
      new TypeReference<>() {};

  private static final String SELECT =
      "SELECT r.id, r.account_id, r.status, r.requested_changes::text AS changes, r.reason,"
          + " r.submitted_at, r.decided_at, r.decision_reason, r.version, s.student_id,"
          + " s.full_name FROM profile_correction_request r"
          + " JOIN student s ON s.account_id = r.account_id";

  private final NamedParameterJdbcTemplate jdbc;
  private final ObjectMapper json;
  private final RowMapper<RequestRow> row;

  public CorrectionRequestStatements(NamedParameterJdbcTemplate jdbc, ObjectMapper json) {
    this.jdbc = jdbc;
    this.json = json;
    this.row =
        (rs, i) ->
            new RequestRow(
                rs.getObject("id", UUID.class),
                rs.getObject("account_id", UUID.class),
                CorrectionRequestStatus.valueOf(rs.getString("status")),
                changes(rs.getString("changes")),
                rs.getString("reason"),
                instant(rs, "submitted_at"),
                instant(rs, "decided_at"),
                rs.getString("decision_reason"),
                rs.getString("student_id"),
                rs.getString("full_name"),
                rs.getLong("version"));
  }

  /** Stores an OPEN request; a second OPEN one of the same student violates {@link #OPEN_INDEX}. */
  public void insertOpen(
      UUID id, UUID accountId, Map<String, String> changes, String reason, Instant now) {
    try {
      jdbc.update(
          "INSERT INTO profile_correction_request (id, account_id, status, requested_changes,"
              + " reason, submitted_at, created_at, created_by, updated_at, updated_by, version)"
              + " VALUES (:id, :account, 'OPEN', CAST(:changes AS jsonb), :reason, :now, :now,"
              + " :account, :now, :account, 0)",
          new MapSqlParameterSource()
              .addValue("id", id)
              .addValue("account", accountId)
              .addValue("changes", write(changes))
              .addValue("reason", reason)
              .addValue("now", at(now)));
    } catch (DataIntegrityViolationException e) {
      throw StudentConstraintTranslator.translateCorrectionWrite(e);
    }
  }

  public Optional<RequestRow> find(UUID id) {
    return jdbc.query(SELECT + " WHERE r.id = :id", Map.of("id", id), row).stream().findFirst();
  }

  /** Reads and locks the request until the end of the transaction. */
  public Optional<LockedCorrectionRequest> lock(UUID id) {
    return jdbc
        .query(
            "SELECT id, account_id, status, requested_changes::text AS changes"
                + " FROM profile_correction_request WHERE id = :id FOR UPDATE",
            Map.of("id", id),
            (rs, i) ->
                new LockedCorrectionRequest(
                    rs.getObject("id", UUID.class),
                    rs.getObject("account_id", UUID.class),
                    CorrectionRequestStatus.valueOf(rs.getString("status")),
                    changes(rs.getString("changes"))))
        .stream()
        .findFirst();
  }

  /** Records the decision on a request the caller has locked and found OPEN. */
  public void decide(
      UUID id, CorrectionRequestStatus decision, UUID admin, String decisionReason, Instant now) {
    jdbc.update(
        "UPDATE profile_correction_request SET status = :status, decided_at = :now,"
            + " decided_by = :admin, decision_reason = :reason, updated_at = :now,"
            + " updated_by = :admin, version = version + 1 WHERE id = :id AND status = 'OPEN'",
        new MapSqlParameterSource()
            .addValue("id", id)
            .addValue("status", decision.name())
            .addValue("admin", admin)
            .addValue("reason", decisionReason)
            .addValue("now", at(now)));
  }

  /** The student's own requests, newest first. */
  public List<RequestRow> ofStudent(UUID accountId, int page, int size) {
    return jdbc.query(
        SELECT
            + " WHERE r.account_id = :account ORDER BY r.submitted_at DESC, r.id"
            + " LIMIT :limit OFFSET :offset",
        new MapSqlParameterSource()
            .addValue("account", accountId)
            .addValue("limit", size)
            .addValue("offset", (long) page * size),
        row);
  }

  public long countOfStudent(UUID accountId) {
    Long n =
        jdbc.queryForObject(
            "SELECT count(*) FROM profile_correction_request WHERE account_id = :account",
            Map.of("account", accountId),
            Long.class);
    return n == null ? 0 : n;
  }

  /** OPEN requests, oldest first: the administrator queue. */
  public List<RequestRow> open(int page, int size) {
    return jdbc.query(
        SELECT
            + " WHERE r.status = 'OPEN' ORDER BY r.submitted_at, r.id LIMIT :limit OFFSET :offset",
        new MapSqlParameterSource().addValue("limit", size).addValue("offset", (long) page * size),
        row);
  }

  public long countOpen() {
    Long n =
        jdbc.queryForObject(
            "SELECT count(*) FROM profile_correction_request WHERE status = 'OPEN'",
            Map.of(),
            Long.class);
    return n == null ? 0 : n;
  }

  private String write(Map<String, String> changes) {
    try {
      return json.writeValueAsString(changes);
    } catch (JacksonException e) {
      throw new IllegalStateException("Cannot write the requested changes", e);
    }
  }

  private Map<String, String> changes(String text) {
    try {
      return json.readValue(text, CHANGES);
    } catch (JacksonException e) {
      throw new IllegalStateException("Cannot read the requested changes", e);
    }
  }

  private static Instant instant(ResultSet rs, String column) throws SQLException {
    Timestamp t = rs.getTimestamp(column);
    return t == null ? null : t.toInstant();
  }

  private static OffsetDateTime at(Instant instant) {
    return instant.atOffset(ZoneOffset.UTC);
  }
}
