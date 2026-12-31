package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.math.*;
import java.time.*;
import java.util.*;
import java.util.regex.Pattern;
import tools.jackson.core.*;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord;
import vn.edu.hust.dmhust.modules.finance.domain.MeterReadingInput;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/** Unwired retained-format reader; it never calculates or certifies external source facts. */
public final class InvoiceLineBasisDecoder {
  private static final String CALCULATION_VERSION = "F15-LINE-CALCULATION-v1";
  private static final String REFERENCES_VERSION = "F15-LINE-SOURCE-REFERENCES-v1";
  private static final String RULE = "S2-F15-VND-HALFUP-LR-UUID-BYTE-V1";
  private static final int MAX_BYTES = 5242880, MAX_RATIONAL_DIGITS = 128;
  private static final Pattern MONEY = Pattern.compile("(?:0|[1-9][0-9]{0,27})");
  private static final Pattern POS_INT = Pattern.compile("[1-9][0-9]*");
  private static final Pattern NON_NEG_INT = Pattern.compile("[0-9]+");
  private static final ZoneId VIETNAM = BusinessCalendar.defaultZone();
  private static final Set<String> CALCULATION_FIELDS =
      Set.of(
          "periodStart",
          "periodEnd",
          "unit",
          "quantity",
          "unitRateVnd",
          "residentBillableNights",
          "actualMonthDays",
          "roomBillableNights",
          "roomConsumption",
          "roundedRoomChargeVnd",
          "exactAmountVnd",
          "roundingAdjustmentVnd",
          "roundingRuleVersion");
  private final ObjectReader reader;

  public enum Problem {
    UNSUPPORTED_FORMAT,
    INVALID_BASIS,
    IDENTITY_MISMATCH,
    INCONSISTENT_CALCULATION
  }

  public enum Unit {
    RESIDENT_NIGHT,
    KWH,
    M3
  }

  public enum SourceKind {
    READING,
    METER_ASSIGNMENT,
    TARIFF,
    RESIDENCY,
    ROOM_TYPE,
    RENT_PRICE,
    RESULT_REVISION,
    RECEIPT_POSTING,
    ADJUSTMENT
  }

  public record Rational(BigInteger numerator, BigInteger denominator) {
    public Rational {
      Objects.requireNonNull(numerator);
      Objects.requireNonNull(denominator);
      if (numerator.signum() < 0 || denominator.signum() <= 0)
        throw new IllegalArgumentException("Invalid rational");
    }
  }

  public record Calculation(
      Instant periodStart,
      Instant periodEnd,
      Unit unit,
      BigDecimal quantity,
      BigDecimal unitRateVnd,
      int residentBillableNights,
      int actualMonthDays,
      Integer roomBillableNights,
      BigDecimal roomConsumption,
      BigInteger roundedRoomChargeVnd,
      Rational exactAmountVnd,
      BigInteger roundingAdjustmentVnd,
      String roundingRuleVersion) {}

  public record SourceReference(SourceKind kind, UUID resourceId, String revision) {
    public SourceReference {
      Objects.requireNonNull(kind);
      Objects.requireNonNull(resourceId);
      Objects.requireNonNull(revision);
    }
  }

  public sealed interface Result permits Available, Unavailable {}

  public record Available(Calculation calculation, List<SourceReference> sourceReferences)
      implements Result {
    public Available {
      Objects.requireNonNull(calculation);
      sourceReferences = List.copyOf(sourceReferences);
    }
  }

  public record Unavailable(Problem problem) implements Result {
    public Unavailable {
      Objects.requireNonNull(problem);
    }
  }

  public InvoiceLineBasisDecoder(ObjectMapper json) {
    reader =
        Objects.requireNonNull(json)
            .readerFor(JsonNode.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
  }

  // TRACE: US-S2-F15-005 AC-S2-F15-005-03
  // TRACE: US-S2-F15-008 AC-S2-F15-008-03
  public Result decode(BillingIssueRecord.Line line) {
    Objects.requireNonNull(line);
    try {
      var basisText = line.exactBasisJson();
      var refsText = line.basisRefsJson();
      if (exceedsMaxBytes(basisText, refsText, MAX_BYTES))
        return new Unavailable(Problem.INVALID_BASIS);
      JsonNode basis = reader.readValue(basisText), refs = reader.readValue(refsText);
      if (!version(basis, CALCULATION_VERSION) || !version(refs, REFERENCES_VERSION))
        return new Unavailable(Problem.UNSUPPORTED_FORMAT);
      closed(
          basis, Set.of("version", "roomId", "roomTypeId", "serviceMonth", "kind", "calculation"));
      closed(refs, Set.of("version", "sourceReferences"));
      if (!MeterReadingInput.uuid(text(basis, "roomId")).equals(line.roomId())
          || !MeterReadingInput.uuid(text(basis, "roomTypeId")).equals(line.roomTypeId())
          || !text(basis, "serviceMonth").equals(line.serviceMonth().toString())
          || !text(basis, "kind").equals(line.kind().name()))
        return new Unavailable(Problem.IDENTITY_MISMATCH);
      var calculation = calculation(basis.get("calculation"), line);
      var sources = refs.get("sourceReferences");
      if (sources == null || !sources.isArray() || sources.isEmpty()) throw invalid();
      var references = new ArrayList<SourceReference>();
      for (var source : sources) {
        closed(source, Set.of("kind", "resourceId", "revision"));
        var revision = text(source, "revision");
        if (revision.isBlank() || revision.codePointCount(0, revision.length()) > 128)
          throw invalid();
        references.add(
            new SourceReference(
                SourceKind.valueOf(text(source, "kind")),
                MeterReadingInput.uuid(text(source, "resourceId")),
                revision));
      }
      return new Available(calculation, references);
    } catch (InvalidBasis invalid) {
      return new Unavailable(invalid.problem);
    } catch (JacksonException
        | IllegalArgumentException
        | ArithmeticException
        | DateTimeException invalid) {
      return new Unavailable(Problem.INVALID_BASIS);
    }
  }

  private static Calculation calculation(JsonNode value, BillingIssueRecord.Line line) {
    closed(value, CALCULATION_FIELDS);
    var start = MeterReadingInput.observed(text(value, "periodStart"));
    var end = MeterReadingInput.observed(text(value, "periodEnd"));
    var opening = line.serviceMonth().atStartOfDay(VIETNAM).toInstant();
    var closing = line.serviceMonth().plusMonths(1).atStartOfDay(VIETNAM).toInstant();
    var quantity = MeterReadingInput.quantity(text(value, "quantity"));
    var rate = MeterReadingInput.quantity(text(value, "unitRateVnd"));
    int nights = integer(value.get("residentBillableNights")),
        days = integer(value.get("actualMonthDays"));
    var exact = value.get("exactAmountVnd");
    closed(exact, Set.of("numerator", "denominator"));
    var numerator = rationalInteger(text(exact, "numerator"), false);
    var denominator = rationalInteger(text(exact, "denominator"), true);
    var adjustment = money(text(value, "roundingAdjustmentVnd"));
    var rule = text(value, "roundingRuleVersion");
    if (!end.isAfter(start)
        || start.isBefore(opening)
        || end.isAfter(closing)
        || quantity.compareTo(line.quantity()) != 0
        || nights != line.nights()
        || days != line.monthDays()
        || !rule.equals(RULE)
        || !rule.equals(line.roundingRuleVersion())
        || adjustment.compareTo(BigInteger.ONE) > 0
        || (numerator.remainder(denominator).signum() == 0 && adjustment.signum() != 0)
        || !numerator.divide(denominator).add(adjustment).equals(line.roundedAmount()))
      throw inconsistent();
    var unit =
        switch (text(value, "unit")) {
          case "resident-night" -> Unit.RESIDENT_NIGHT;
          case "kWh" -> Unit.KWH;
          case "m3" -> Unit.M3;
          default -> throw invalid();
        };
    Integer roomNights = null;
    BigDecimal consumption = null;
    BigInteger roomCharge = null;
    BigInteger expectedNumerator, expectedDenominator;
    if (line.kind() == BillingIssueRecord.Kind.RENT) {
      if (unit != Unit.RESIDENT_NIGHT
          || !value.get("roomBillableNights").isNull()
          || !value.get("roomConsumption").isNull()
          || !value.get("roundedRoomChargeVnd").isNull()
          || quantity.compareTo(BigDecimal.valueOf(nights)) != 0) throw inconsistent();
      expectedNumerator = rate.unscaledValue().multiply(BigInteger.valueOf(nights));
      expectedDenominator = BigInteger.TEN.pow(rate.scale()).multiply(BigInteger.valueOf(days));
    } else {
      if ((line.kind() == BillingIssueRecord.Kind.WATER && unit != Unit.M3)
          || (line.kind() == BillingIssueRecord.Kind.ELECTRICITY && unit != Unit.KWH))
        throw inconsistent();
      roomNights = integer(value.get("roomBillableNights"));
      consumption = MeterReadingInput.quantity(text(value, "roomConsumption"));
      roomCharge = money(text(value, "roundedRoomChargeVnd"));
      if (roomNights < 1 || roomNights < nights || consumption.compareTo(quantity) != 0)
        throw inconsistent();
      expectedNumerator = roomCharge.multiply(BigInteger.valueOf(nights));
      expectedDenominator = BigInteger.valueOf(roomNights);
    }
    if (!numerator.multiply(expectedDenominator).equals(expectedNumerator.multiply(denominator)))
      throw inconsistent();
    return new Calculation(
        start,
        end,
        unit,
        quantity,
        rate,
        nights,
        days,
        roomNights,
        consumption,
        roomCharge,
        new Rational(numerator, denominator),
        adjustment,
        rule);
  }

  private static boolean version(JsonNode value, String expected) {
    return value != null
        && value.isObject()
        && value.get("version") != null
        && value.get("version").isString()
        && value.get("version").asText().equals(expected);
  }

  private static void closed(JsonNode value, Set<String> names) {
    if (value == null || !value.isObject() || !new HashSet<>(value.propertyNames()).equals(names))
      throw invalid();
  }

  private static String text(JsonNode value, String field) {
    var property = value.get(field);
    if (property == null || !property.isString()) throw invalid();
    return property.asText();
  }

  private static boolean exceedsMaxBytes(String first, String second, int maxBytes) {
    long charLen = (long) first.length() + second.length();
    if (charLen > maxBytes) return true;
    if (charLen * 3L <= maxBytes) return false;
    long bytes = utf8ByteLengthBounded(first, 0L, maxBytes);
    if (bytes > maxBytes) return true;
    return utf8ByteLengthBounded(second, bytes, maxBytes) > maxBytes;
  }

  private static long utf8ByteLengthBounded(String value, long initial, int maxBytes) {
    long total = initial;
    int len = value.length();
    for (int i = 0; i < len; i++) {
      char c = value.charAt(i);
      if (c < 0x80) {
        total += 1;
      } else if (c < 0x800) {
        total += 2;
      } else if (Character.isHighSurrogate(c)
          && i + 1 < len
          && Character.isLowSurrogate(value.charAt(i + 1))) {
        total += 4;
        i++;
      } else if (Character.isSurrogate(c)) {
        total += 1;
      } else {
        total += 3;
      }
      if (total > maxBytes) return total;
    }
    return total;
  }

  private static BigInteger money(String value) {
    if (!MONEY.matcher(value).matches()) throw invalid();
    return new BigInteger(value);
  }

  private static BigInteger rationalInteger(String value, boolean positive) {
    if (value.length() > MAX_RATIONAL_DIGITS
        || !(positive ? POS_INT : NON_NEG_INT).matcher(value).matches()) throw invalid();
    return new BigInteger(value);
  }

  private static int integer(JsonNode value) {
    if (value == null || !value.isIntegralNumber()) throw invalid();
    int result = new BigInteger(value.asText()).intValueExact();
    if (result < 0) throw invalid();
    return result;
  }

  private static InvalidBasis invalid() {
    return new InvalidBasis(Problem.INVALID_BASIS);
  }

  private static InvalidBasis inconsistent() {
    return new InvalidBasis(Problem.INCONSISTENT_CALCULATION);
  }

  private static final class InvalidBasis extends IllegalArgumentException {
    private static final long serialVersionUID = 1L;
    private final Problem problem;

    private InvalidBasis(Problem problem) {
      this.problem = problem;
    }
  }
}
