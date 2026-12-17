package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.time.LocalDate;
import java.util.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.application.port.read.UtilityCorrectionTargetReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.*;

@Repository
public class UtilityCorrectionTargetReadRepositoryAdapter
    implements UtilityCorrectionTargetReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public UtilityCorrectionTargetReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-007 AC-S2-F15-007-01 AC-S2-F15-007-02 BR-RT-03
  @Override
  public List<InvoiceIdentity> issuedTargets(
      Set<UUID> roomIds,
      Meter.Utility utility,
      LocalDate fromMonth,
      LocalDate untilMonthExclusive) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException(
          "Correction discovery requires caller source-guarded write transaction");
    var rooms = Set.copyOf(roomIds);
    Objects.requireNonNull(utility);
    Objects.requireNonNull(fromMonth);
    Objects.requireNonNull(untilMonthExclusive);
    if (rooms.size() > 250
        || fromMonth.getDayOfMonth() != 1
        || untilMonthExclusive.getDayOfMonth() != 1
        || !untilMonthExclusive.isAfter(fromMonth))
      throw new IllegalArgumentException("Invalid correction target scope");
    if (rooms.isEmpty()) return List.of();
    var parameters =
        new MapSqlParameterSource("rooms", rooms)
            .addValue("kind", utility.name())
            .addValue("fromMonth", fromMonth)
            .addValue("untilMonth", untilMonthExclusive);
    var targets =
        jdbc.query(
            """
            SELECT DISTINCT i.id,m.student_account_id,m.billing_month
            FROM finance_invoice i
            JOIN finance_month_result m ON m.id=i.month_result_id
            JOIN finance_invoice_line l ON l.invoice_id=i.id
            WHERE l.room_id IN (:rooms) AND l.kind=:kind
              AND l.service_month>=:fromMonth AND l.service_month<:untilMonth
            ORDER BY m.student_account_id,m.billing_month,i.id
            LIMIT 251
            """,
            parameters,
            (rs, row) ->
                new InvoiceIdentity(
                    rs.getObject("id", UUID.class),
                    rs.getObject("student_account_id", UUID.class),
                    rs.getDate("billing_month").toLocalDate()));
    if (targets.size() > 250)
      throw new IllegalStateException("Correction requires a larger reviewed atomic scope");
    return List.copyOf(targets);
  }
}
