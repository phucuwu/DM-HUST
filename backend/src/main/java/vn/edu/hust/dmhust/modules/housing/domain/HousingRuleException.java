package vn.edu.hust.dmhust.modules.housing.domain;

import java.util.Objects;

/**
 * A housing rule refused the operation. {@link HousingError.Kind#DETAIL} errors name the input
 * field; the web layer turns them into 400 {@code VALIDATION_FAILED} with one detail.
 */
public class HousingRuleException extends RuntimeException {

  private final HousingError error;
  private final String field;

  public HousingRuleException(HousingError error) {
    this(error, null, error.message());
  }

  public HousingRuleException(HousingError error, String field, String message) {
    super(message);
    this.error = Objects.requireNonNull(error, "error");
    this.field = field;
  }

  public static HousingRuleException invalid(String field, String message) {
    return new HousingRuleException(HousingError.INVALID, field, message);
  }

  public HousingError error() {
    return error;
  }

  /** The input field a {@link HousingError.Kind#DETAIL} error is about; null otherwise. */
  public String field() {
    return field;
  }
}
