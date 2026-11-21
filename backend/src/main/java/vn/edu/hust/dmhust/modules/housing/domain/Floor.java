package vn.edu.hust.dmhust.modules.housing.domain;

import java.util.regex.Pattern;

/**
 * A room's floor (DEC BQ-06e, BQ-13; research R8): text that is a whole number from 1 without
 * leading zeros, so {@code "0"}, {@code "01"} and {@code "Hầm"} are refused. The upper bound is the
 * building's floor count, compared as integers ({@code 9 < 10}, not {@code "9" > "10"}).
 */
public record Floor(String text, long value) {

  /** The same rule as the database CHECK {@code floor ~ '^[1-9][0-9]*$'}. */
  private static final Pattern FORMAT = Pattern.compile("^[1-9][0-9]*$");

  /** Longer texts are above any floor count an {@code int} can hold. */
  private static final int MAX_EXACT_DIGITS = 18;

  public static final int MAX_LENGTH = 20;

  /**
   * @throws HousingRuleException {@code INVALID} on field {@code floor} for a blank or malformed
   *     text
   */
  public static Floor parse(String raw) {
    String text = raw == null ? "" : raw.strip();
    if (!FORMAT.matcher(text).matches() || text.length() > MAX_LENGTH) {
      throw HousingRuleException.invalid(
          "floor", "Must be a whole number from 1, without leading zeros.");
    }
    long value = text.length() > MAX_EXACT_DIGITS ? Long.MAX_VALUE : Long.parseLong(text);
    return new Floor(text, value);
  }

  /**
   * @throws HousingRuleException {@code FLOOR_OUT_OF_RANGE} when this floor is above {@code
   *     floorCount}
   */
  public void requireWithin(int floorCount) {
    if (value > floorCount) {
      throw new HousingRuleException(
          HousingError.FLOOR_OUT_OF_RANGE,
          "floor",
          "Floor " + text + " is above the building's floor count of " + floorCount + ".");
    }
  }
}
