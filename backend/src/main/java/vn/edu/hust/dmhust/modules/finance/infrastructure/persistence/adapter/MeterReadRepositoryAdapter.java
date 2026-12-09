package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.MeterReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;

@Repository
public class MeterReadRepositoryAdapter implements MeterReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public MeterReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01
  @Override
  public Optional<Meter> find(UUID id) {
    return jdbc
        .query(
            "SELECT id,utility,unit,register_identity,normalized_identity,register_limit FROM finance_meter WHERE id=:id",
            new MapSqlParameterSource("id", id),
            (r, n) ->
                new Meter(
                    r.getObject("id", UUID.class),
                    Meter.Utility.valueOf(r.getString("utility")),
                    r.getString("unit"),
                    r.getString("register_identity"),
                    r.getString("normalized_identity"),
                    r.getBigDecimal("register_limit")))
        .stream()
        .findFirst();
  }
}
