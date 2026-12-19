package vn.edu.hust.dmhust.modules.notification.application.debtreport;

import java.math.BigInteger;
import java.util.UUID;

/**
 * One student's total over the whole filtered report (AC-S2-F17-006-03): the sum of the student's
 * positive outstanding amounts, and their credit separately. Both are {@code null} when one of the
 * student's balances, or the report, is flagged.
 */
public record StudentDebtTotal(UUID studentAccountId, BigInteger outstanding, BigInteger credit) {}
