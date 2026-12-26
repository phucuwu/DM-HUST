package vn.edu.hust.dmhust.modules.notification.infrastructure.persistence.adapter;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.notification.application.port.read.RecordOutcomeReadRepository;
import vn.edu.hust.dmhust.modules.notification.application.port.read.RecordOutcomeRow;

/** JDBC adapter for {@link RecordOutcomeReadRepository}. */
@Repository
public class RecordOutcomeReadRepositoryAdapter implements RecordOutcomeReadRepository {

  private final NamedParameterJdbcOperations jdbc;

  public RecordOutcomeReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F17-008 AC-S2-F17-008-06
  @Override
  public List<RecordOutcomeRow> outcomes(
      Set<String> sources, String recordType, String recordRef, Set<String> kinds) {
    if (sources.isEmpty() || kinds.isEmpty()) {
      return List.of();
    }
    return jdbc.query(
        "SELECT kind, min(outcome_recorded_at) AS first_recorded_at FROM notice"
            + " WHERE source IN (:sources) AND record_type = :recordType"
            + " AND record_ref = :recordRef AND kind IN (:kinds)"
            + " GROUP BY kind ORDER BY kind",
        new MapSqlParameterSource()
            .addValue("sources", sources)
            .addValue("recordType", recordType)
            .addValue("recordRef", recordRef)
            .addValue("kinds", kinds),
        (rs, i) ->
            new RecordOutcomeRow(
                rs.getString("kind"),
                rs.getObject("first_recorded_at", OffsetDateTime.class).toInstant()));
  }
}
