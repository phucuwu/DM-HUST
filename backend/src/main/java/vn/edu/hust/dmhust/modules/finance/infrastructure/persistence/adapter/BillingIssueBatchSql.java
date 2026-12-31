package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord;

/** Batched PostgreSQL {@code UNNEST} statements for {@link BillingIssueWriteRepositoryAdapter}. */
final class BillingIssueBatchSql {

  record AdvanceRow(
      UUID resultId, UUID basisRevisionId, UUID studentAccountId, String state, UUID childId) {}

  private record InvoiceLineRow(UUID invoiceId, BillingIssueRecord.Line line) {}

  private static final String ADVANCE_UPDATE_SQL =
      """
      UPDATE finance_month_result m
      SET state=u.state,revision=m.revision+1,current_revision_id=u.child
      FROM UNNEST(?::uuid[],?::uuid[],?::uuid[],?::text[],?::uuid[])
        AS u(result_id,basis_id,student_id,state,child),
        finance_month_result_revision r
      WHERE m.id=u.result_id AND m.student_account_id=u.student_id AND m.billing_month=?
        AND m.state='PREVIEW' AND m.current_revision_id=u.basis_id
        AND m.revision<9223372036854775807
        AND r.id=u.basis_id AND r.result_id=m.id AND r.revision=m.revision AND r.state='PREVIEW'
      """;
  private static final String ADVANCE_INSERT_REVISION_SQL =
      """
      INSERT INTO finance_month_result_revision(
        id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id)
      SELECT u.child,m.id,m.revision,u.state,r.basis_json,r.source_coverage_json,?,?
      FROM UNNEST(?::uuid[],?::uuid[],?::uuid[],?::text[])
        AS u(result_id,basis_id,child,state)
      JOIN finance_month_result m ON m.id=u.result_id AND m.current_revision_id=u.child
      JOIN finance_month_result_revision r ON r.id=u.basis_id AND r.result_id=m.id
      """;
  private static final String INSERT_INVOICE_SQL =
      """
      INSERT INTO finance_invoice(
        id,month_result_id,reference,issued_at,due_date,original_total,basis_revision,
        issued_ledger_revision)
      SELECT u.id,m.id,u.reference,?,?,u.total,u.basis,?
      FROM UNNEST(?::uuid[],?::uuid[],?::uuid[],?::uuid[],?::text[],?::numeric[])
        AS u(id,result_id,basis,student_id,reference,total)
      JOIN finance_month_result m
        ON m.id=u.result_id AND m.student_account_id=u.student_id
       AND m.billing_month=? AND m.state='ISSUED'
      """;
  private static final String INSERT_LINE_SQL =
      """
      INSERT INTO finance_invoice_line(
        id,invoice_id,room_id,room_type_id,service_month,kind,nights,month_days,quantity,
        exact_basis,rounded_amount,rounding_rule_version,assignment_revision,basis_refs_json,
        rent_revision,reading_revision,tariff_revision)
      SELECT u.id,u.invoice_id,u.room_id,u.room_type_id,u.service_month,u.kind,u.nights,
             u.month_days,u.quantity,u.exact_basis::jsonb,u.rounded_amount,
             u.rounding_rule_version,u.assignment_revision,u.basis_refs_json::jsonb,
             u.rent_revision,u.reading_revision,u.tariff_revision
      FROM UNNEST(
        ?::uuid[],?::uuid[],?::uuid[],?::uuid[],?::date[],?::text[],?::int[],?::int[],
        ?::numeric[],?::text[],?::numeric[],?::text[],?::text[],?::text[],?::text[],
        ?::text[],?::text[])
        AS u(id,invoice_id,room_id,room_type_id,service_month,kind,nights,month_days,quantity,
             exact_basis,rounded_amount,rounding_rule_version,assignment_revision,basis_refs_json,
             rent_revision,reading_revision,tariff_revision)
      """;

  private BillingIssueBatchSql() {}

  static void advanceAll(
      NamedParameterJdbcOperations jdbc,
      List<AdvanceRow> rows,
      LocalDate month,
      UUID actor,
      Instant at) {
    int n = rows.size();
    var resultIds = new UUID[n];
    var basisIds = new UUID[n];
    var studentIds = new UUID[n];
    var states = new String[n];
    var childIds = new UUID[n];
    for (int i = 0; i < n; i++) {
      var row = rows.get(i);
      resultIds[i] = row.resultId();
      basisIds[i] = row.basisRevisionId();
      studentIds[i] = row.studentAccountId();
      states[i] = row.state();
      childIds[i] = row.childId();
    }
    var timestamp = Timestamp.from(at);
    jdbc.getJdbcOperations()
        .execute(
            (ConnectionCallback<Void>)
                connection -> {
                  try (PreparedStatement ps = connection.prepareStatement(ADVANCE_UPDATE_SQL)) {
                    ps.setArray(1, connection.createArrayOf("uuid", resultIds));
                    ps.setArray(2, connection.createArrayOf("uuid", basisIds));
                    ps.setArray(3, connection.createArrayOf("uuid", studentIds));
                    ps.setArray(4, connection.createArrayOf("text", states));
                    ps.setArray(5, connection.createArrayOf("uuid", childIds));
                    ps.setObject(6, month);
                    int changed = ps.executeUpdate();
                    if (changed != n)
                      throw new IllegalArgumentException(
                          "Missing, stale or already issued preview");
                  }
                  try (PreparedStatement ps =
                      connection.prepareStatement(ADVANCE_INSERT_REVISION_SQL)) {
                    ps.setTimestamp(1, timestamp);
                    ps.setObject(2, actor);
                    ps.setArray(3, connection.createArrayOf("uuid", resultIds));
                    ps.setArray(4, connection.createArrayOf("uuid", basisIds));
                    ps.setArray(5, connection.createArrayOf("uuid", childIds));
                    ps.setArray(6, connection.createArrayOf("text", states));
                    int changed = ps.executeUpdate();
                    if (changed != n)
                      throw new IllegalStateException("Cannot retain issued result revision");
                  }
                  return null;
                });
  }

  static void insertInvoices(
      NamedParameterJdbcOperations jdbc,
      List<BillingIssueRecord> charged,
      LocalDate month,
      LocalDate due,
      long revision,
      Instant at) {
    int n = charged.size();
    var ids = new UUID[n];
    var resultIds = new UUID[n];
    var basisIds = new UUID[n];
    var studentIds = new UUID[n];
    var references = new String[n];
    var totals = new BigDecimal[n];
    for (int i = 0; i < n; i++) {
      var item = charged.get(i);
      ids[i] = item.invoiceId();
      resultIds[i] = item.resultId();
      basisIds[i] = item.basisRevisionId();
      studentIds[i] = item.studentAccountId();
      references[i] = "F15-" + item.invoiceId();
      totals[i] = new BigDecimal(item.originalTotal());
    }
    var timestamp = Timestamp.from(at);
    jdbc.getJdbcOperations()
        .execute(
            (ConnectionCallback<Void>)
                connection -> {
                  try (PreparedStatement ps = connection.prepareStatement(INSERT_INVOICE_SQL)) {
                    ps.setTimestamp(1, timestamp);
                    ps.setObject(2, due);
                    ps.setLong(3, revision);
                    ps.setArray(4, connection.createArrayOf("uuid", ids));
                    ps.setArray(5, connection.createArrayOf("uuid", resultIds));
                    ps.setArray(6, connection.createArrayOf("uuid", basisIds));
                    ps.setArray(7, connection.createArrayOf("uuid", studentIds));
                    ps.setArray(8, connection.createArrayOf("text", references));
                    ps.setArray(9, connection.createArrayOf("numeric", totals));
                    ps.setObject(10, month);
                    int inserted = ps.executeUpdate();
                    if (inserted != n)
                      throw new IllegalStateException("Issued result identity changed");
                  }
                  return null;
                });
  }

  static void insertLines(NamedParameterJdbcOperations jdbc, List<BillingIssueRecord> charged) {
    var rows = new ArrayList<InvoiceLineRow>();
    for (var item : charged)
      for (var line : item.lines()) rows.add(new InvoiceLineRow(item.invoiceId(), line));
    if (rows.isEmpty()) return;
    int n = rows.size();
    var ids = new UUID[n];
    var invoiceIds = new UUID[n];
    var roomIds = new UUID[n];
    var roomTypeIds = new UUID[n];
    var serviceMonths = new Date[n];
    var kinds = new String[n];
    var nights = new Integer[n];
    var monthDays = new Integer[n];
    var quantities = new BigDecimal[n];
    var exactBases = new String[n];
    var amounts = new BigDecimal[n];
    var roundings = new String[n];
    var assignments = new String[n];
    var basisRefs = new String[n];
    var rentRevisions = new String[n];
    var readingRevisions = new String[n];
    var tariffRevisions = new String[n];
    for (int i = 0; i < n; i++) {
      var row = rows.get(i);
      var line = row.line();
      ids[i] = line.id();
      invoiceIds[i] = row.invoiceId();
      roomIds[i] = line.roomId();
      roomTypeIds[i] = line.roomTypeId();
      serviceMonths[i] = Date.valueOf(line.serviceMonth());
      kinds[i] = line.kind().name();
      nights[i] = line.nights();
      monthDays[i] = line.monthDays();
      quantities[i] = line.quantity();
      exactBases[i] = line.exactBasisJson();
      amounts[i] = new BigDecimal(line.roundedAmount());
      roundings[i] = line.roundingRuleVersion();
      assignments[i] = line.assignmentRevision();
      basisRefs[i] = line.basisRefsJson();
      rentRevisions[i] = line.rentRevision();
      readingRevisions[i] = line.readingRevision();
      tariffRevisions[i] = line.tariffRevision();
    }
    jdbc.getJdbcOperations()
        .execute(
            (ConnectionCallback<Void>)
                connection -> {
                  try (PreparedStatement ps = connection.prepareStatement(INSERT_LINE_SQL)) {
                    ps.setArray(1, connection.createArrayOf("uuid", ids));
                    ps.setArray(2, connection.createArrayOf("uuid", invoiceIds));
                    ps.setArray(3, connection.createArrayOf("uuid", roomIds));
                    ps.setArray(4, connection.createArrayOf("uuid", roomTypeIds));
                    ps.setArray(5, connection.createArrayOf("date", serviceMonths));
                    ps.setArray(6, connection.createArrayOf("text", kinds));
                    ps.setArray(7, connection.createArrayOf("int4", nights));
                    ps.setArray(8, connection.createArrayOf("int4", monthDays));
                    ps.setArray(9, connection.createArrayOf("numeric", quantities));
                    ps.setArray(10, connection.createArrayOf("text", exactBases));
                    ps.setArray(11, connection.createArrayOf("numeric", amounts));
                    ps.setArray(12, connection.createArrayOf("text", roundings));
                    ps.setArray(13, connection.createArrayOf("text", assignments));
                    ps.setArray(14, connection.createArrayOf("text", basisRefs));
                    ps.setArray(15, connection.createArrayOf("text", rentRevisions));
                    ps.setArray(16, connection.createArrayOf("text", readingRevisions));
                    ps.setArray(17, connection.createArrayOf("text", tariffRevisions));
                    int inserted = ps.executeUpdate();
                    if (inserted != n)
                      throw new IllegalStateException(
                          "Expected " + n + " invoice lines inserted, got " + inserted);
                  }
                  return null;
                });
  }
}
