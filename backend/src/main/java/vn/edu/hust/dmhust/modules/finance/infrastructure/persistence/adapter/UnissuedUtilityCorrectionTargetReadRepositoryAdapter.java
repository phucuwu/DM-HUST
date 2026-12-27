package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.time.LocalDate;
import java.util.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.application.port.read.UnissuedUtilityCorrectionTargetReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;

@Repository
public class UnissuedUtilityCorrectionTargetReadRepositoryAdapter
    implements UnissuedUtilityCorrectionTargetReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public UnissuedUtilityCorrectionTargetReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-007 AC-S2-F15-007-01 AC-S2-F15-007-02 BR-RT-03
  @Override
  public List<Target> targets(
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
    // Neither an opaque sources object nor absent charge lines can certify room non-membership.
    // Read all current PREVIEW/NO_CHARGE identities in the month window, never just positive lines.
    var rows =
        jdbc.query(
            """
            SELECT m.id,m.student_account_id,m.billing_month,m.state,m.revision,
                   r.id AS current_revision_id
            FROM finance_month_result m
            LEFT JOIN finance_month_result_revision r
              ON r.id=m.current_revision_id AND r.result_id=m.id
                 AND r.revision=m.revision AND r.state=m.state
            WHERE m.state IN ('PREVIEW','NO_CHARGE')
              AND m.billing_month>=:fromMonth AND m.billing_month<:untilMonth
            ORDER BY m.student_account_id,m.billing_month,m.id
            LIMIT 251
            """,
            new MapSqlParameterSource("fromMonth", fromMonth)
                .addValue("untilMonth", untilMonthExclusive),
            (rs, ordinal) -> {
              var revisionId = rs.getObject("current_revision_id", UUID.class);
              if (revisionId == null)
                throw new IllegalStateException("Inconsistent current month-result revision");
              return new Target(
                  rs.getObject("id", UUID.class),
                  rs.getObject("student_account_id", UUID.class),
                  rs.getDate("billing_month").toLocalDate(),
                  State.valueOf(rs.getString("state")),
                  rs.getLong("revision"),
                  revisionId);
            });
    if (rows.isEmpty()) return List.of();
    throw new ScopeUnavailableException(
        rows.size() > 250 ? Reason.TARGET_LIMIT_EXCEEDED : Reason.UNKNOWN_PERSISTED_SCOPE, rows);
  }
}
