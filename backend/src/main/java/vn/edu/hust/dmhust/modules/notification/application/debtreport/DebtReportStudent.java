package vn.edu.hust.dmhust.modules.notification.application.debtreport;

import java.util.Objects;
import java.util.UUID;

/**
 * The Student ID and full name of a debt report row's student (AC-S2-F17-006-01), from S2-F12's
 * label contract {@code student.contract.StudentLabels} (C-04), which record 34 lets 2.08 read.
 * Only a student whose label is known has one; the row then shows no ID or name.
 */
public record DebtReportStudent(String studentId, String fullName) {

  public DebtReportStudent {
    Objects.requireNonNull(studentId, "studentId");
    Objects.requireNonNull(fullName, "fullName");
  }

  /** The fingerprint text of this label; the length keeps the ID and the name apart. */
  String canonical(UUID accountId) {
    return accountId + "|" + studentId.length() + ":" + studentId + "|" + fullName;
  }
}
