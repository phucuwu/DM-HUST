package vn.edu.hust.dmhust.modules.finance.api;

import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * Request-value parsing shared by the Finance controllers (S3-F19 RF-04). Each controller used to
 * repeat the same identifier check; the error is unchanged: a validation failure with code {@code
 * INVALID} and the message "Invalid &lt;field&gt;.".
 */
final class FinanceRequestValues {

  private static final Pattern UUID_TEXT =
      Pattern.compile(
          "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

  private FinanceRequestValues() {}

  /**
   * The canonical 8-4-4-4-12 hexadecimal UUID in {@code value}.
   *
   * @throws DomainException a validation error on {@code field} if {@code value} is missing or not
   *     in that form
   */
  // TRACE: US-S3-F19-003 AC-S3-F19-003-03
  static UUID uuid(String value, String field) {
    if (value == null || !UUID_TEXT.matcher(value).matches()) throw invalid(field);
    return UUID.fromString(value);
  }

  private static DomainException invalid(String field) {
    return DomainException.validation(
        List.of(new ValidationError(field, "INVALID", "Invalid " + field + ".")));
  }
}
