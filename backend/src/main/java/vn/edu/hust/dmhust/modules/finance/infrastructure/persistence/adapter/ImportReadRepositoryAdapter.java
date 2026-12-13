package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.util.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectReader;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ImportReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingImport;

@Repository
public class ImportReadRepositoryAdapter implements ImportReadRepository {
  private static final TypeReference<List<ReadingImport.RowReport>> REPORT =
      new TypeReference<>() {};
  private final NamedParameterJdbcOperations jdbc;
  private final ObjectReader reports;

  public ImportReadRepositoryAdapter(NamedParameterJdbcOperations jdbc, ObjectMapper json) {
    this.jdbc = jdbc;
    this.reports = json.readerFor(REPORT);
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  @Override
  public Optional<ReadingImport> find(UUID id) {
    return jdbc
        .query(
            "SELECT * FROM finance_import WHERE id=:id",
            new MapSqlParameterSource("id", id),
            (rs, n) ->
                new ReadingImport(
                    rs.getObject("id", UUID.class),
                    rs.getObject("parent_import_id", UUID.class),
                    rs.getObject("source_reference", UUID.class),
                    rs.getString("source_digest"),
                    rs.getObject("actor", UUID.class),
                    rs.getTimestamp("recorded_at").toInstant(),
                    rs.getLong("revision"),
                    ReadingImport.Outcome.valueOf(rs.getString("outcome")),
                    rs.getTimestamp("accepted_at") == null
                        ? null
                        : rs.getTimestamp("accepted_at").toInstant(),
                    rs.getObject("accepted_by", UUID.class),
                    reports.readValue(rs.getString("row_report"))))
        .stream()
        .findFirst();
  }
}
