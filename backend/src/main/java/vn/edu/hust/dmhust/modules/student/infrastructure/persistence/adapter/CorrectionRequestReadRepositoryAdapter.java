package vn.edu.hust.dmhust.modules.student.infrastructure.persistence.adapter;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.student.application.port.read.CorrectionRequestReadRepository;
import vn.edu.hust.dmhust.modules.student.application.port.read.CorrectionRequestRow;
import vn.edu.hust.dmhust.modules.student.domain.CorrectionRequestStatus;
import vn.edu.hust.dmhust.modules.student.infrastructure.persistence.jpa.ProfileCorrectionRequestJpaRepository;

/** Read-only adapter for {@link CorrectionRequestReadRepository}. */
@Repository
public class CorrectionRequestReadRepositoryAdapter implements CorrectionRequestReadRepository {

  private static final TypeReference<LinkedHashMap<String, String>> CHANGES =
      new TypeReference<>() {};

  private static final String SELECT_COLUMNS =
      "SELECT r.id, r.account_id, r.status, r.requested_changes::text AS changes, r.reason,"
          + " r.submitted_at, r.decided_at, r.decision_reason, r.version, s.student_id,"
          + " s.full_name";

  private static final String JOIN_STUDENT = " JOIN student s ON s.account_id = r.account_id";
  private static final String SELECT =
      SELECT_COLUMNS + " FROM profile_correction_request r" + JOIN_STUDENT;

  private final ProfileCorrectionRequestJpaRepository jpa;
  private final NamedParameterJdbcTemplate jdbc;
  private final ObjectMapper json;
  private final RowMapper<CorrectionRequestRow> row;

  public CorrectionRequestReadRepositoryAdapter(
      ProfileCorrectionRequestJpaRepository jpa,
      NamedParameterJdbcTemplate jdbc,
      ObjectMapper json) {
    this.jpa = jpa;
    this.jdbc = jdbc;
    this.json = json;
    this.row =
        (rs, i) ->
            new CorrectionRequestRow(
                rs.getObject("id", UUID.class),
                rs.getObject("account_id", UUID.class),
                CorrectionRequestStatus.valueOf(rs.getString("status")),
                changes(rs.getString("changes")),
                rs.getString("reason"),
                StudentRowMappers.instant(rs, "submitted_at"),
                StudentRowMappers.instant(rs, "decided_at"),
                rs.getString("decision_reason"),
                rs.getString("student_id"),
                rs.getString("full_name"),
                rs.getLong("version"));
  }

  @Override
  public Optional<CorrectionRequestRow> find(UUID id) {
    return jdbc.query(SELECT + " WHERE r.id = :id", Map.of("id", id), row).stream().findFirst();
  }

  /** The student's own requests, newest first. */
  @Override
  public List<CorrectionRequestRow> ofStudent(UUID accountId, int page, int size) {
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

  @Override
  public long countOfStudent(UUID accountId) {
    return jpa.countByAccountId(accountId);
  }

  /** OPEN requests, oldest first: the administrator queue. */
  // TRACE: US-S1-F03-008 AC-S1-F03-008-05
  @Override
  public List<CorrectionRequestRow> open(int page, int size) {
    return jdbc.query(
        SELECT_COLUMNS
            + " FROM (SELECT * FROM profile_correction_request WHERE status = 'OPEN'"
            + " ORDER BY submitted_at, id LIMIT :limit OFFSET :offset) r"
            + JOIN_STUDENT
            + " ORDER BY r.submitted_at, r.id",
        new MapSqlParameterSource().addValue("limit", size).addValue("offset", (long) page * size),
        row);
  }

  @Override
  public long countOpen() {
    return jpa.countByStatus(CorrectionRequestStatus.OPEN);
  }

  private Map<String, String> changes(String text) {
    try {
      return json.readValue(text, CHANGES);
    } catch (JacksonException e) {
      throw new IllegalStateException("Cannot read the requested changes", e);
    }
  }
}
