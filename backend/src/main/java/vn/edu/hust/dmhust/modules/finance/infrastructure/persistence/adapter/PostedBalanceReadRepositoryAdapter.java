package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.math.BigInteger;
import java.sql.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PostedBalanceReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.*;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;

@Repository
public class PostedBalanceReadRepositoryAdapter implements PostedBalanceReadRepository {
  private final NamedParameterJdbcOperations jdbc;
  private final Clock clock;

  public PostedBalanceReadRepositoryAdapter(NamedParameterJdbcOperations jdbc, Clock clock) {
    this.jdbc = jdbc;
    this.clock = clock;
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-03 AC-S2-F15-008-04
  @Override
  public BalanceReference capture(Instant asOf) {
    time(asOf);
    var heads =
        jdbc.queryForList(
            "SELECT ledger_revision FROM finance_publication_fence WHERE id=1",
            new MapSqlParameterSource(),
            Long.class);
    if (heads.size() != 1 || heads.getFirst() == null)
      throw new IllegalStateException("Missing Finance publication producer");
    return new BalanceReference(asOf.truncatedTo(ChronoUnit.MICROS), heads.getFirst());
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-01 BR-S2-PAY-02
  // TRACE: US-S2-F15-008 AC-S2-F15-008-02 AC-S2-F15-008-03 AC-S2-F15-008-04
  // TRACE: US-S2-F15-008 AC-S2-F15-008-05
  @Override
  public BalancePage read(
      BalanceReference ref,
      BalanceFilter filter,
      Optional<InvoiceKey> after,
      int limit,
      Optional<LocalDate> due) {
    var query = prepare(ref, filter, after, limit, due, PostedBalanceSql.query(), true);
    return JitOffRead.query(
        jdbc,
        query.sql(),
        query.params(),
        (ResultSetExtractor<BalancePage>)
            rs -> {
              if (!rs.next())
                throw new IllegalStateException("Missing Finance publication producer");
              if (ref.ledgerRevision() > rs.getLong("committed_revision"))
                throw new IllegalArgumentException("Reference exceeds committed ledger cut");
              if (!rs.getBoolean("cursor_valid"))
                throw new IllegalArgumentException("Cursor is outside the reference/filter result");
              boolean complete = rs.getBoolean("producer_complete");
              var reasons =
                  reasons(rs.getBoolean("totals_missing"), rs.getBoolean("totals_inconsistent"));
              var totals =
                  new BalanceTotals(
                      rs.getLong("invoice_count"),
                      complete ? amount(rs, "total_original") : null,
                      complete ? amount(rs, "total_adjustments") : null,
                      complete ? amount(rs, "total_charges") : null,
                      complete ? amount(rs, "total_receipts") : null,
                      complete ? amount(rs, "total_outstanding") : null,
                      complete ? amount(rs, "total_credit") : null,
                      new KnownBalanceTotals(
                          amount(rs, "total_original"),
                          amount(rs, "known_outstanding"),
                          amount(rs, "known_credit")),
                      complete);
              var rows = readRows(rs, ref);
              boolean more = rows.size() > limit;
              if (more) rows.removeLast();
              return new BalancePage(
                  rows,
                  totals,
                  complete,
                  reasons,
                  ref,
                  more ? Optional.of(rows.getLast().key()) : Optional.empty());
            });
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-01 BR-S2-PAY-02
  // TRACE: US-S2-F15-008 AC-S2-F15-008-03 AC-S2-F15-008-04
  @Override
  public BalanceSlice readRows(
      BalanceReference ref,
      BalanceFilter filter,
      Optional<InvoiceKey> after,
      int limit,
      Optional<LocalDate> due) {
    return slice(
        prepare(ref, filter, after, limit, due, PostedBalanceSql.rowsQuery(), false), ref, limit);
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-05
  @Override
  public BalanceSlice readReportRows(
      BalanceReference ref, BalanceFilter filter, InvoiceKey after, int limit) {
    return slice(
        prepare(
            ref,
            filter,
            Optional.of(after),
            limit,
            Optional.empty(),
            PostedBalanceSql.reportRowsQuery(),
            false),
        ref,
        limit);
  }

  private BalanceSlice slice(Prepared query, BalanceReference ref, int limit) {
    return JitOffRead.query(
        jdbc,
        query.sql(),
        query.params(),
        (ResultSetExtractor<BalanceSlice>)
            rs -> {
              if (!rs.next())
                throw new IllegalStateException("Missing Finance publication producer");
              if (ref.ledgerRevision() > rs.getLong("committed_revision"))
                throw new IllegalArgumentException("Reference exceeds committed ledger cut");
              var rows = readRows(rs, ref);
              boolean more = rows.size() > limit;
              if (more) rows.removeLast();
              return new BalanceSlice(
                  rows, ref, more ? Optional.of(rows.getLast().key()) : Optional.empty());
            });
  }

  private record Prepared(String sql, MapSqlParameterSource params) {}

  private Prepared prepare(
      BalanceReference ref,
      BalanceFilter filter,
      Optional<InvoiceKey> after,
      int limit,
      Optional<LocalDate> due,
      String template,
      boolean validateCursor) {
    Objects.requireNonNull(filter);
    Objects.requireNonNull(after);
    Objects.requireNonNull(due);
    time(ref.asOf());
    if (limit < 1 || limit > 15000)
      throw new IllegalArgumentException("Invalid balance read limit");
    var p =
        new MapSqlParameterSource("revision", ref.ledgerRevision())
            .addValue("asOf", Timestamp.from(ref.asOf()))
            .addValue("status", filter.status().name())
            .addValue("limit", limit + 1);
    var scope = new ArrayList<String>();
    if (filter.studentIds().isPresent()) {
      if (filter.studentIds().get().isEmpty()) scope.add("FALSE");
      else {
        scope.add("m.student_account_id IN (:students)");
        p.addValue("students", filter.studentIds().get());
      }
    }
    filter
        .billingMonthFrom()
        .ifPresent(d -> {
          scope.add("m.billing_month>=:monthFrom");
          p.addValue("monthFrom", d);
        });
    filter
        .billingMonthTo()
        .ifPresent(d -> {
          scope.add("m.billing_month<=:monthTo");
          p.addValue("monthTo", d);
        });
    due.ifPresent(d -> {
      scope.add("i.due_date=:due");
      p.addValue("due", d);
    });
    String predicate = scope.isEmpty() ? "TRUE" : String.join(" AND ", scope);
    String cursor = "TRUE", afterClause = "TRUE";
    if (after.isPresent()) {
      var key = after.get();
      p.addValue("afterMonth", key.billingMonth())
          .addValue("afterStudent", key.studentAccountId())
          .addValue("afterId", key.invoiceId());
      String tuple = "(billing_month,student_account_id,id)";
      String values = "(:afterMonth,:afterStudent,:afterId)";
      if (validateCursor) {
        cursor = "EXISTS(SELECT 1 FROM filtered WHERE " + tuple + "=" + values + ")";
      }
      afterClause = tuple + ">" + values;
    }
    var sql =
        template
            .replace("/*SCOPE*/", predicate)
            .replace("/*CURSOR*/", cursor)
            .replace("/*AFTER*/", afterClause);
    return new Prepared(sql, p);
  }

  private static List<BalanceRow> readRows(ResultSet rs, BalanceReference ref) throws SQLException {
    var rows = new ArrayList<BalanceRow>();
    do {
      if (rs.getObject("id") == null) continue;
      boolean ready = rs.getBoolean("row_complete");
      rows.add(
          new BalanceRow(
              rs.getObject("id", UUID.class),
              rs.getString("invoice_reference"),
              rs.getObject("student_account_id", UUID.class),
              rs.getObject("billing_month", LocalDate.class),
              rs.getObject("due_date", LocalDate.class),
              amount(rs, "original_total"),
              ready ? amount(rs, "net_adjustments") : null,
              ready ? amount(rs, "charges") : null,
              ready ? amount(rs, "net_receipts") : null,
              ready ? amount(rs, "outstanding") : null,
              ready ? amount(rs, "credit") : null,
              ready,
              reasons(rs.getBoolean("row_missing"), rs.getBoolean("row_inconsistent")),
              new KnownPostedAmounts(
                  amount(rs, "original_postings"),
                  amount(rs, "net_adjustments"),
                  amount(rs, "net_receipts")),
              ref));
    } while (rs.next());
    return rows;
  }

  private void time(Instant asOf) {
    if (Objects.requireNonNull(asOf).isAfter(clock.instant()))
      throw new IllegalArgumentException("Future financial reference");
  }

  private static BigInteger amount(ResultSet rs, String name) throws SQLException {
    return rs.getBigDecimal(name).toBigIntegerExact();
  }

  private static Set<SourceProblem> reasons(boolean missing, boolean inconsistent) {
    var result = EnumSet.noneOf(SourceProblem.class);
    if (missing) result.add(SourceProblem.MISSING);
    if (inconsistent) result.add(SourceProblem.INCONSISTENT);
    return result;
  }
}
