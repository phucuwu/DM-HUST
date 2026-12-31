package vn.edu.hust.dmhust.modules.finance.application.audit;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.platform.audit.AuditContext;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * The Finance mutation audit catalog (S2-F15 T129/T133/T241, AC-S2-F15-010-01), agreed in record 29
 * (AU-1 to AU-7) from {@code
 * specs/015-s2-metering-billing/contracts/finance-audit-catalog-proposal.md}. Every entry is
 * written with domain {@code FINANCE} and role {@code FINANCE_STAFF}, the role the command's fresh
 * authorization established (AU-3), inside the command's own transaction after its business write,
 * so audit failure rolls the command back. A request replay, a no-op and a refusal write no entry
 * (AU-4). Corrections link to their original through the shared target and the Finance origin id in
 * {@code newValues}, never {@code correctsEventId} (AU-6, L-c). Payloads carry ids, exact decimal
 * strings and revisions only: no file bytes, receipts, credentials, tokens or profile data.
 */
// TRACE: US-S2-F15-010 AC-S2-F15-010-01
public final class FinanceAudit {

  /** The audit domain of every Finance entry ({@link AuditContext#DOMAINS}). */
  public static final String DOMAIN = "FINANCE";

  /** The role the fresh Finance authorization establishes (AU-3). */
  public static final String ROLE = RoleCode.FINANCE_STAFF.name();

  public static final String METER_CREATED = "METER_CREATED";
  public static final String METER_ASSIGNED = "METER_ASSIGNED";
  public static final String METER_REPLACED = "METER_REPLACED";
  public static final String READING_IMPORT_ACCEPTED = "READING_IMPORT_ACCEPTED";
  public static final String READING_CORRECTED = "READING_CORRECTED";
  public static final String TARIFF_SCHEDULED = "TARIFF_SCHEDULED";
  public static final String TARIFF_AMENDED = "TARIFF_AMENDED";
  public static final String TARIFF_CANCELLED = "TARIFF_CANCELLED";
  public static final String INVOICE_ISSUED = "INVOICE_ISSUED";
  public static final String MONTH_RESULT_NO_CHARGE = "MONTH_RESULT_NO_CHARGE";

  /**
   * A completed month result reopened as a PREVIEW: by the reopen route ({@code
   * ManageMonthResultReopenResourceHandler}) or by a correction whose recalculated NO_CHARGE month
   * became positive ({@code ManageCorrectionEffectHandler}).
   */
  public static final String MONTH_RESULT_REOPENED = "MONTH_RESULT_REOPENED";

  public static final String CHARGE_ADJUSTED = "CHARGE_ADJUSTED";

  /**
   * A confirmed receipt posted to an invoice through {@code ReceiptPosting} (record 29 P-5/AU-8,
   * declared per AU-7 in C's emission PR). Target {@link #TARGET_PAYMENT_ACTION} / F16 action id,
   * the record of its {@code PAYMENT_CLAIM_CONFIRMED} outcome.
   */
  public static final String PAYMENT_POSTED = "PAYMENT_POSTED";

  /**
   * A reversal or move of an earlier posted receipt action (record 29 P-3/P-5). Target {@link
   * #TARGET_PAYMENT_ACTION} / the correcting action id; the corrected action id is in the values.
   */
  public static final String PAYMENT_POSTING_CORRECTED = "PAYMENT_POSTING_CORRECTED";

  /**
   * The context of an entry a Finance Staff command of S2-F16 writes; the history filters on it.
   */
  // TRACE: US-S2-F17-008 AC-S2-F17-008-06
  public static final AuditContext STAFF_CONTEXT = new AuditContext(DOMAIN, ROLE, null, null);

  /** The context of an entry a student's own claim command writes. */
  public static final AuditContext STUDENT_CONTEXT =
      new AuditContext(DOMAIN, RoleCode.STUDENT.name(), null, null);

  /** Every Finance event type of the agreed catalog. */
  public static final Set<String> EVENT_TYPES =
      Set.of(
          METER_CREATED,
          METER_ASSIGNED,
          METER_REPLACED,
          READING_IMPORT_ACCEPTED,
          READING_CORRECTED,
          TARIFF_SCHEDULED,
          TARIFF_AMENDED,
          TARIFF_CANCELLED,
          INVOICE_ISSUED,
          MONTH_RESULT_NO_CHARGE,
          MONTH_RESULT_REOPENED,
          CHARGE_ADJUSTED,
          PAYMENT_POSTED,
          PAYMENT_POSTING_CORRECTED);

  public static final String TARGET_METER = "METER";
  public static final String TARGET_READING_IMPORT = "READING_IMPORT";
  public static final String TARGET_READING = "READING";
  public static final String TARGET_TARIFF = "TARIFF";
  public static final String TARGET_INVOICE = "INVOICE";
  public static final String TARGET_MONTH_RESULT = "MONTH_RESULT";
  public static final String TARGET_ADJUSTMENT = "ADJUSTMENT";
  public static final String TARGET_PAYMENT_ACTION = "PAYMENT_ACTION";

  /** The business zone in which service and effective months start. */
  public static final ZoneId BUSINESS_ZONE = BusinessCalendar.defaultZone();

  private FinanceAudit() {}

  /**
   * One Finance Staff entry. {@code reason} is the operator's required reason or null; {@code
   * effectiveAt} the effective or service time, null when the change takes effect when recorded.
   */
  // TRACE: US-S2-F15-010 AC-S2-F15-010-01
  public static AuditEntry byFinanceStaff(
      UUID actor,
      String eventType,
      String targetType,
      UUID target,
      Map<String, Object> oldValues,
      Map<String, Object> newValues,
      String reason,
      Instant effectiveAt) {
    if (!EVENT_TYPES.contains(eventType))
      throw new IllegalArgumentException("Undeclared Finance audit event " + eventType);
    return AuditEntry.byUser(
            Objects.requireNonNull(actor),
            eventType,
            targetType,
            Objects.requireNonNull(target).toString(),
            oldValues,
            newValues)
        .withReason(reason)
        .withContext(new AuditContext(DOMAIN, ROLE, effectiveAt, null));
  }

  /** One entry of a Finance Staff payment command of S2-F16, found in the Finance history. */
  // TRACE: US-S2-F17-008 AC-S2-F17-008-06
  public static AuditEntry staffEntry(
      UUID actor,
      String eventType,
      String targetType,
      String target,
      Map<String, Object> oldValues,
      Map<String, Object> newValues) {
    return AuditEntry.byUser(actor, eventType, targetType, target, oldValues, newValues)
        .withContext(STAFF_CONTEXT);
  }

  /** The first instant of {@code month} in the business zone. */
  public static Instant monthStart(LocalDate month) {
    return month.withDayOfMonth(1).atStartOfDay(BUSINESS_ZONE).toInstant();
  }

  /** Ordered audit values; null values are kept, every value is converted by {@link #value}. */
  public static Map<String, Object> values(Object... pairs) {
    if (pairs.length % 2 != 0) throw new IllegalArgumentException("Unpaired audit values");
    var result = new LinkedHashMap<String, Object>();
    for (int i = 0; i < pairs.length; i += 2) result.put((String) pairs[i], value(pairs[i + 1]));
    return result;
  }

  /**
   * A JSON-safe audit value: exact money and quantities as plain decimal strings, ids, dates and
   * instants as their ISO text, numbers and booleans as they are.
   */
  static Object value(Object raw) {
    return switch (raw) {
      case null -> null;
      case BigDecimal decimal -> decimal.toPlainString();
      case BigInteger integer -> integer.toString();
      case Long number -> number;
      case Integer number -> number;
      case Boolean flag -> flag;
      case String text -> text;
      case Collection<?> items -> List.copyOf(items.stream().map(FinanceAudit::value).toList());
      default -> raw.toString();
    };
  }
}
