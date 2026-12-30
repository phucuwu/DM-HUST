package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ReceiptVerificationReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceiptVerificationWriteRepository.Observation;

@Repository
public class ReceiptVerificationReadRepositoryAdapter implements ReceiptVerificationReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public ReceiptVerificationReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F16-004 AC-S2-F16-004-02 BR-S2-PAY-01 BR-S2-PAY-02
  @Override
  public Page listOpen(int page, int size, String sort) {
    if (page < 0 || size < 1 || size > 100)
      throw new IllegalArgumentException("Invalid receipt exception page");
    String order =
        switch (sort) {
          case "openedAt,asc" -> "x.opened_at ASC, x.id ASC";
          case "openedAt,desc" -> "x.opened_at DESC, x.id ASC";
          case "id,asc" -> "x.id ASC";
          case "id,desc" -> "x.id DESC";
          default -> throw new IllegalArgumentException("Invalid receipt exception sort");
        };
    return jdbc.query(
        """
        WITH open_exceptions AS (
          SELECT e.id, e.opened_at, e.kind, e.receipt_id, e.reason, e.claim_id
          FROM finance_receipt_exception e WHERE NOT EXISTS (
            SELECT 1 FROM finance_receipt_exception_resolution r WHERE r.exception_id = e.id)
        )
        SELECT counts.total, x.* FROM (SELECT count(*) AS total FROM open_exceptions) counts
        LEFT JOIN LATERAL (
          SELECT x.* FROM open_exceptions x ORDER BY __ORDER__ LIMIT :limit OFFSET :offset
        ) x ON TRUE
        ORDER BY __ORDER__
        """
            .replace("__ORDER__", order),
        new MapSqlParameterSource("limit", size).addValue("offset", (long) page * size),
        (ResultSetExtractor<Page>)
            rs -> {
              if (!rs.next()) throw new IllegalStateException("Missing receipt exception count");
              long total = rs.getLong("total");
              var items = new ArrayList<Observation>();
              do {
                UUID id = rs.getObject("id", UUID.class);
                if (id != null) {
                  items.add(
                      new Observation(
                          id,
                          rs.getTimestamp("opened_at").toInstant(),
                          rs.getString("kind"),
                          rs.getObject("receipt_id", UUID.class),
                          rs.getString("reason"),
                          rs.getObject("claim_id", UUID.class),
                          null));
                }
              } while (rs.next());
              return new Page(items, page, size, total, Math.toIntExact(Math.ceilDiv(total, size)));
            });
  }

  // TRACE: US-S2-F16-004 AC-S2-F16-004-01 BR-S2-PAY-01 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  @Override
  public Optional<byte[]> bankEvidence(UUID receiptId) {
    return jdbc
        .query(
            "SELECT bank_extract FROM finance_bank_receipt WHERE id = :id",
            Map.of("id", receiptId),
            (row, index) -> row.getBytes("bank_extract"))
        .stream()
        .findFirst();
  }
}
