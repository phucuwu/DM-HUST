package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.time.LocalDate;
import java.util.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.InvoiceReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.InvoiceIdentity;

@Repository
public class InvoiceReadRepositoryAdapter implements InvoiceReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public InvoiceReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-007 AC-S2-F15-007-02
  @Override
  public Optional<InvoiceIdentity> identify(UUID invoiceId) {
    return jdbc
        .query(
            """
            SELECT i.id,m.student_account_id,m.billing_month FROM finance_invoice i
            JOIN finance_month_result m ON m.id=i.month_result_id WHERE i.id=:id
            """,
            new MapSqlParameterSource("id", Objects.requireNonNull(invoiceId)),
            (rs, n) ->
                new InvoiceIdentity(
                    rs.getObject("id", UUID.class),
                    rs.getObject("student_account_id", UUID.class),
                    rs.getObject("billing_month", LocalDate.class)))
        .stream()
        .findFirst();
  }

  // TRACE: US-S2-F15-007 AC-S2-F15-007-01 AC-S2-F15-007-02
  @Override
  public Optional<LedgerPosition> ledgerPosition(UUID invoiceId) {
    return jdbc
        .query(
            """
            SELECT (SELECT max(e.ledger_revision) FROM finance_ledger_event e
                    WHERE e.invoice_id=i.id) AS invoice_revision,
                   (SELECT f.ledger_revision FROM finance_publication_fence f WHERE f.id=1)
                     AS head_revision
            FROM finance_invoice i WHERE i.id=:id
            """,
            new MapSqlParameterSource("id", Objects.requireNonNull(invoiceId)),
            (rs, n) ->
                new LedgerPosition(rs.getLong("invoice_revision"), rs.getLong("head_revision")))
        .stream()
        .findFirst();
  }
}
