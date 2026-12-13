package vn.edu.hust.dmhust.modules.finance.domain;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.*;

/** Meter identity only; no rent/capacity override or synthetic room assignment. */
public record Meter(
    UUID id,
    Utility utility,
    String unit,
    String identifier,
    String normalizedIdentity,
    BigDecimal registerLimit) {
  public enum Utility {
    ELECTRICITY,
    WATER
  }

  public Meter {
    Objects.requireNonNull(id);
    Objects.requireNonNull(utility);
    identifier = display(identifier);
    if (!(utility == Utility.ELECTRICITY ? "kWh" : "m3").equals(unit))
      throw new IllegalArgumentException("Utility/unit mismatch");
    if (!normalized(identifier).equals(normalizedIdentity))
      throw new IllegalArgumentException("Noncanonical meter identity");
    if (registerLimit != null) {
      ExactMoney.quantity(registerLimit);
      if (registerLimit.signum() == 0)
        throw new IllegalArgumentException("Configured register limit must be positive");
    }
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01
  public static Meter create(
      UUID id, Utility utility, String unit, String identifier, BigDecimal limit) {
    String cleaned = display(identifier);
    return new Meter(id, utility, unit, cleaned, normalized(cleaned), limit);
  }

  private static String display(String value) {
    String result =
        Normalizer.normalize(Objects.requireNonNull(value).strip(), Normalizer.Form.NFC);
    if (result.isBlank()
        || result.codePointCount(0, result.length()) > 128
        || result.codePoints().anyMatch(Character::isISOControl))
      throw new IllegalArgumentException("Invalid meter identity");
    return result;
  }

  private static String normalized(String value) {
    return Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFC);
  }
}
