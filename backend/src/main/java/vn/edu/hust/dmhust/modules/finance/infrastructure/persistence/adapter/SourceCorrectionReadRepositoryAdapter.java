package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.util.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.SourceCorrectionReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.SourceCorrection;

@Repository
public class SourceCorrectionReadRepositoryAdapter implements SourceCorrectionReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public SourceCorrectionReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-08
  @Override
  public Optional<SourceCorrection> find(UUID id) {
    return read("id=:id", new MapSqlParameterSource("id", Objects.requireNonNull(id)));
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-08
  @Override
  public Optional<SourceCorrection> origin(
      String kind, UUID source, String previous, String corrected) {
    return read(
        "source_kind=:kind AND source_id=:source AND previous_revision=:previous AND corrected_revision=:corrected",
        new MapSqlParameterSource("kind", Objects.requireNonNull(kind))
            .addValue("source", Objects.requireNonNull(source))
            .addValue("previous", Objects.requireNonNull(previous))
            .addValue("corrected", Objects.requireNonNull(corrected)));
  }

  // TRACE: AC-S2-F15-007-02
  @Override
  public Optional<SourceCorrection> latest(String kind, UUID source) {
    return read(
        "source_kind=:kind AND source_id=:source"
            + " ORDER BY cast(split_part(corrected_revision,':',1) AS bigint) DESC LIMIT 1",
        new MapSqlParameterSource("kind", Objects.requireNonNull(kind))
            .addValue("source", Objects.requireNonNull(source)));
  }

  private Optional<SourceCorrection> read(String predicate, MapSqlParameterSource p) {
    return jdbc
        .query(
            """
            SELECT id,source_kind,source_id,previous_revision,corrected_revision,evidence_reference,reason,actor_id,recorded_at
            FROM finance_source_correction WHERE
            """
                + predicate,
            p,
            (r, n) ->
                new SourceCorrection(
                    r.getObject("id", UUID.class),
                    r.getString("source_kind"),
                    r.getObject("source_id", UUID.class),
                    r.getString("previous_revision"),
                    r.getString("corrected_revision"),
                    r.getObject("evidence_reference", UUID.class),
                    r.getString("reason"),
                    r.getObject("actor_id", UUID.class),
                    r.getTimestamp("recorded_at").toInstant()))
        .stream()
        .findFirst();
  }
}
