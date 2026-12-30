package vn.edu.hust.dmhust.modules.notification.application.debtreport;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.notification.domain.CsvWriter;
import vn.edu.hust.dmhust.modules.notification.domain.DebtReportLine;
import vn.edu.hust.dmhust.modules.notification.domain.NotificationError;
import vn.edu.hust.dmhust.platform.audit.AuditContext;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * Exports a viewed debt report as CSV (US-S2-F17-007): reauthorizes, recomputes the report at the
 * viewed reference, refuses a changed or flagged result and audits the export.
 */
@Service
public class ManageDebtReportExportHandler {

  /** The audit event of an export. */
  public static final String EXPORTED = "DEBT_REPORT_EXPORTED";

  /** The CSV columns: the report reference, then the row fields of contracts/http-api.md §2. */
  static final List<String> HEADER =
      List.of(
          "reference",
          "invoiceRef",
          "studentAccountId",
          "studentId",
          "studentName",
          "billingMonth",
          "dueDate",
          "originalCharges",
          "netAdjustments",
          "adjustedCharges",
          "netConfirmedReceipts",
          "outstanding",
          "credit");

  /**
   * The business context of an export entry (research R-07), so that the financial audit-history
   * search finds it: domain FINANCE and the exporter's role. The export has no effective time of a
   * source process (data-model.md, {@code effective_at}); its reference is in the values.
   */
  static final AuditContext FINANCE_CONTEXT =
      new AuditContext("FINANCE", RoleCode.FINANCE_STAFF.name(), null, null);

  private static final DateTimeFormatter FILE_TIME =
      DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

  private final ReadDebtReportHandler reports;
  private final Permissions permissions;
  private final IdentityQueries identity;
  private final AuditRecorder audit;
  private final TransactionTemplate transaction;

  public ManageDebtReportExportHandler(
      ReadDebtReportHandler reports,
      Permissions permissions,
      IdentityQueries identity,
      AuditRecorder audit,
      PlatformTransactionManager transactions) {
    this.reports = reports;
    this.permissions = permissions;
    this.identity = identity;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
  }

  /**
   * The CSV of the report the caller viewed: the same rows and columns, the reference on each row.
   *
   * @param query the viewed report's reference and filters; the reference is required
   * @param fingerprint the viewed report's {@code resultFingerprint}
   * @throws DomainException 409 {@code REPORT_CHANGED} when the recomputed result differs, 409
   *     {@code REPORT_INCOMPLETE} when a result is flagged; nothing is exported or audited
   */
  // TRACE: US-S2-F17-007 AC-S2-F17-007-01 AC-S2-F17-007-02 AC-S2-F17-007-03 AC-S2-F17-007-04
  public DebtReportExport export(DebtReportQuery query, String fingerprint) {
    permissions.require(Operation.FINANCE_DEBT_REPORT_EXPORT);
    List<ValidationError> errors = new ArrayList<>();
    if (query.reference() == null) {
      errors.add(new ValidationError("reference", "REQUIRED", "Is required."));
    }
    if (fingerprint == null || fingerprint.isBlank()) {
      errors.add(new ValidationError("fingerprint", "REQUIRED", "Is required."));
    }
    if (!errors.isEmpty()) {
      throw DomainException.validation(errors);
    }
    UUID actor =
        identity
            .current()
            .orElseThrow(
                () -> DomainException.unauthenticated("AUTH_REQUIRED", "Sign in to continue."))
            .accountId();
    return transaction.execute(status -> {
      DebtReport report = reports.report(query);
      if (!report.resultFingerprint().equals(fingerprint.strip())) {
        throw NotificationError.REPORT_CHANGED.exception();
      }
      if (report.flagged()) {
        throw NotificationError.REPORT_INCOMPLETE.exception();
      }
      audit.record(
          AuditEntry.byUser(
                  actor, EXPORTED, "DEBT_REPORT", report.resultFingerprint(), null, values(report))
              .withContext(FINANCE_CONTEXT));
      return new DebtReportExport(
          "debt-report-" + FILE_TIME.format(report.reference()) + ".csv", csv(report));
    });
  }

  private static String csv(DebtReport report) {
    String reference = report.reference().toString();
    List<List<String>> rows = new ArrayList<>(report.rows().size());
    for (DebtReportLine line : report.rows()) {
      var student = report.student(line.studentAccountId());
      rows.add(
          List.of(
              reference,
              line.invoiceRef(),
              line.studentAccountId().toString(),
              student.map(DebtReportStudent::studentId).orElse(""),
              student.map(DebtReportStudent::fullName).orElse(""),
              line.billingMonth().toString(),
              line.dueDate().toString(),
              line.originalCharges().toString(),
              line.netAdjustments().toString(),
              line.adjustedCharges().toString(),
              line.netConfirmedReceipts().toString(),
              line.outstanding().toString(),
              line.credit().toString()));
    }
    return CsvWriter.write(HEADER, rows);
  }

  /** The exporter is the entry's actor; the values hold the reference, filters and counts only. */
  private static Map<String, Object> values(DebtReport report) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("reference", report.reference().toString());
    DebtReportFilters filters = report.filters();
    if (filters.studentAccountId() != null) {
      values.put("studentAccountId", filters.studentAccountId().toString());
    }
    if (filters.billingMonth() != null) {
      values.put("billingMonth", filters.billingMonth().toString());
    }
    values.put("status", filters.statuses().stream().map(Enum::name).toList());
    values.put("rowCount", report.rows().size());
    values.put("studentCount", report.studentTotals().size());
    return values;
  }
}
