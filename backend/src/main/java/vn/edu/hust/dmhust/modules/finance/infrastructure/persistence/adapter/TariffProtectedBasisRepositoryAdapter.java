package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.time.LocalDate;
import java.util.Objects;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.TariffProtectedBasisRepository;

@Repository
public class TariffProtectedBasisRepositoryAdapter implements TariffProtectedBasisRepository {
  private final NamedParameterJdbcOperations jdbc;

  public TariffProtectedBasisRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-003 AC-S2-F15-003-01
  @Override
  public boolean hasRecordedResultFrom(LocalDate effectiveMonth) {
    Objects.requireNonNull(effectiveMonth);
    if (effectiveMonth.getDayOfMonth() != 1)
      throw new IllegalArgumentException("Tariff effective month must start on day one");
    Boolean used =
        jdbc.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM finance_month_result WHERE billing_month>=:month)",
            new MapSqlParameterSource("month", effectiveMonth),
            Boolean.class);
    if (used == null) throw new IllegalStateException("Missing protected-basis result");
    return used;
  }
}
