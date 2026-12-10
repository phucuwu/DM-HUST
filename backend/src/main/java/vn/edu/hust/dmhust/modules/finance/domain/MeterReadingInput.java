package vn.edu.hust.dmhust.modules.finance.domain;

import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;
import java.util.regex.Pattern;

/** Shared lexical rules for reading files and structured meter evidence. */
public final class MeterReadingInput {
  private static final Pattern UUID_TEXT =
      Pattern.compile(
          "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
  private static final Pattern DECIMAL =
      Pattern.compile("(?:0|[1-9][0-9]{0,11})(?:\\.[0-9]{1,6})?");
  private static final Pattern OBSERVED =
      Pattern.compile(
          "[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}(?:\\.[0-9]{1,6})?(?:Z|[+-][0-9]{2}:[0-9]{2})");

  private MeterReadingInput() {}

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-06
  public static UUID uuid(String value) {
    if (!UUID_TEXT.matcher(value).matches()) throw new IllegalArgumentException("UUID_INVALID");
    return UUID.fromString(value);
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-06
  public static BigDecimal quantity(String value) {
    if (!DECIMAL.matcher(value).matches()) throw new IllegalArgumentException("DECIMAL_INVALID");
    return ExactMoney.quantity(new BigDecimal(value));
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-06
  public static Instant observed(String value) {
    if (!OBSERVED.matcher(value).matches()) throw new IllegalArgumentException("TIMESTAMP_INVALID");
    try {
      return OffsetDateTime.parse(value).toInstant();
    } catch (DateTimeException invalid) {
      throw new IllegalArgumentException("TIMESTAMP_INVALID", invalid);
    }
  }
}
