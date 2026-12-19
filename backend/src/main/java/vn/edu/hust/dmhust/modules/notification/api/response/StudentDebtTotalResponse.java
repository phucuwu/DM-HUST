package vn.edu.hust.dmhust.modules.notification.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigInteger;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.notification.application.debtreport.StudentDebtTotal;

/**
 * One student's total over the whole filtered report, in whole VND; null when one of the student's
 * balances, or the report, is flagged.
 */
@Schema(name = "StudentDebtTotal")
public record StudentDebtTotalResponse(
    UUID studentAccountId, BigInteger outstanding, BigInteger credit) {

  public static StudentDebtTotalResponse from(StudentDebtTotal total) {
    return new StudentDebtTotalResponse(
        total.studentAccountId(), total.outstanding(), total.credit());
  }
}
