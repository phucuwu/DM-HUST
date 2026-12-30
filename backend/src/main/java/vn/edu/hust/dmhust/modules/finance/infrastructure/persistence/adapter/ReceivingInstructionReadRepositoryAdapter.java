package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.UUID;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ReceivingInstructionReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceivingInstructionWriteRepository.Page;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceivingInstructionWriteRepository.Sort;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceivingInstructionWriteRepository.Version;

@Repository
public class ReceivingInstructionReadRepositoryAdapter
    implements ReceivingInstructionReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public ReceivingInstructionReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F16-002 AC-S2-F16-002-01 BR-AUTH-03 BR-AUTH-04
  @Override
  public Page history(int page, int size, Sort sort) {
    if (page < 0 || size < 1 || size > 100) {
      throw new IllegalArgumentException("Invalid receiving instruction history page");
    }
    String order =
        switch (sort) {
          case EFFECTIVE_ASC -> "v.effective_from ASC, v.id ASC";
          case EFFECTIVE_DESC -> "v.effective_from DESC, v.id ASC";
          case ID_ASC -> "v.id ASC";
          case ID_DESC -> "v.id DESC";
        };
    return jdbc.query(
        """
        WITH history AS (
          SELECT v.id, v.account_id, a.bank, v.beneficiary, a.account_number,
                 v.effective_from, lead(v.effective_from) OVER (ORDER BY v.effective_from)
                   AS effective_until,
                 v.reason
          FROM finance_receiving_instruction_version v
          JOIN finance_receiving_account a ON a.id = v.account_id
        )
        SELECT counts.total, v.* FROM (SELECT count(*) AS total FROM history) counts
        LEFT JOIN LATERAL (
          SELECT v.* FROM history v ORDER BY __ORDER__ LIMIT :limit OFFSET :offset
        ) v ON TRUE
        ORDER BY __ORDER__
        """
            .replace("__ORDER__", order),
        new MapSqlParameterSource("limit", size).addValue("offset", (long) page * size),
        (ResultSetExtractor<Page>)
            rs -> {
              if (!rs.next()) {
                throw new IllegalStateException("Missing receiving instruction history count");
              }
              long total = rs.getLong("total");
              var items = new ArrayList<Version>();
              do {
                if (rs.getObject("id", UUID.class) != null) {
                  items.add(readVersion(rs));
                }
              } while (rs.next());
              return new Page(items, page, size, total, Math.toIntExact(Math.ceilDiv(total, size)));
            });
  }

  static Version readVersion(ResultSet row) throws SQLException {
    var until = row.getTimestamp("effective_until");
    return new Version(
        row.getObject("id", UUID.class),
        row.getObject("account_id", UUID.class),
        row.getString("bank"),
        row.getString("beneficiary"),
        row.getString("account_number"),
        row.getTimestamp("effective_from").toInstant(),
        until == null ? null : until.toInstant(),
        row.getString("reason"));
  }
}
