package vn.edu.hust.dmhust.modules.student.infrastructure.persistence.adapter;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.student.domain.CorrectionRequestStatus;
import vn.edu.hust.dmhust.modules.student.domain.LockedCorrectionRequest;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.CorrectionRequestWriteRepository;
import vn.edu.hust.dmhust.modules.student.infrastructure.persistence.StudentConstraintTranslator;

/**
 * Write adapter for {@code profile_correction_request} (ERD v1 revision 4; data-model.md). The
 * partial unique index {@link StudentConstraintTranslator#OPEN_INDEX} admits one OPEN request per
 * student, so two parallel submissions cannot both be stored.
 */
@Repository
public class CorrectionRequestWriteRepositoryAdapter implements CorrectionRequestWriteRepository {

  private static final TypeReference<LinkedHashMap<String, String>> CHANGES =
      new TypeReference<>() {};

  private final NamedParameterJdbcTemplate jdbc;
  private final ObjectMapper json;

  public CorrectionRequestWriteRepositoryAdapter(
      NamedParameterJdbcTemplate jdbc, ObjectMapper json) {
    this.jdbc = jdbc;
    this.json = json;
  }

  /**
   * Stores an OPEN request; a second OPEN one of the same student violates {@link
   * StudentConstraintTranslator#OPEN_INDEX}.
   */
  @Override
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
              .addValue("now", StudentRowMappers.atUtc(now)));
    } catch (DataIntegrityViolationException e) {
      throw StudentConstraintTranslator.translateCorrectionWrite(e);
    }
  }

  /** Reads and locks the request until the end of the transaction. */
  @Override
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
  @Override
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
            .addValue("now", StudentRowMappers.atUtc(now)));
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
}
