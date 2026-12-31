package vn.edu.hust.dmhust.modules.finance.application.billing;

import static org.assertj.core.api.Assertions.*;

import java.math.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord;

/** Synthetic retained v1 facts exercise decoding, not an actual admitted source producer. */
class InvoiceLineBasisDecoderTest {
  @Test
  @Tag("AC-S2-F15-005-03")
  @Tag("AC-S2-F15-008-03")
  void integralQuotaCannotReceiveAnExtraUnitButFractionalRentMayReceiveAnAllocatedUnit()
      throws Exception {
    var integral = calculation();
    integral.put("unitRateVnd", "30");
    integral.put("exactAmountVnd", Map.of("numerator", "1", "denominator", "1"));
    integral.put("roundingAdjustmentVnd", "1");
    unavailable(
        line(
            BillingIssueRecord.Kind.RENT,
            BigDecimal.ONE,
            BigInteger.TWO,
            basis(integral, BillingIssueRecord.Kind.RENT),
            references()));

    // Total rent is rounded before apportionment: per-line HALF_UP is not the allocation rule.
    var fractional = calculation();
    fractional.put("roundingAdjustmentVnd", "1");
    assertThat(
            decoder.decode(
                line(
                    BillingIssueRecord.Kind.RENT,
                    BigDecimal.ONE,
                    BigInteger.ONE,
                    basis(fractional, BillingIssueRecord.Kind.RENT),
                    references())))
        .isInstanceOf(InvoiceLineBasisDecoder.Available.class);
  }

  private static final String RULE = "S2-F15-VND-HALFUP-LR-UUID-BYTE-V1";
  private final ObjectMapper json = new ObjectMapper();
  private final InvoiceLineBasisDecoder decoder = new InvoiceLineBasisDecoder(json);
  private final UUID room = UUID.randomUUID(), type = UUID.randomUUID(), source = UUID.randomUUID();

  private String basis() throws Exception {
    return json.writeValueAsString(
        Map.of(
            "version",
            "F15-LINE-CALCULATION-v1",
            "roomId",
            room.toString(),
            "roomTypeId",
            type.toString(),
            "serviceMonth",
            "2026-11-01",
            "kind",
            "RENT",
            "calculation",
            calculation()));
  }

  private Map<String, Object> calculation() {
    var fields = new LinkedHashMap<String, Object>();
    fields.put("periodStart", "2026-10-31T17:00:00Z");
    fields.put("periodEnd", "2026-11-01T17:00:00Z");
    fields.put("unit", "resident-night");
    fields.put("quantity", "1");
    fields.put("unitRateVnd", "10");
    fields.put("residentBillableNights", 1);
    fields.put("actualMonthDays", 30);
    fields.put("roomBillableNights", null);
    fields.put("roomConsumption", null);
    fields.put("roundedRoomChargeVnd", null);
    fields.put("exactAmountVnd", Map.of("numerator", "1", "denominator", "3"));
    fields.put("roundingAdjustmentVnd", "0");
    fields.put("roundingRuleVersion", RULE);
    return fields;
  }

  private String references() throws Exception {
    return json.writeValueAsString(
        Map.of(
            "version",
            "F15-LINE-SOURCE-REFERENCES-v1",
            "sourceReferences",
            List.of(
                Map.of(
                    "kind",
                    "RENT_PRICE",
                    "resourceId",
                    source.toString(),
                    "revision",
                    "synthetic-rent-v1"))));
  }

  private BillingIssueRecord.Line line(String basis, String refs) {
    return new BillingIssueRecord.Line(
        UUID.randomUUID(),
        room,
        type,
        LocalDate.of(2026, 11, 1),
        BillingIssueRecord.Kind.RENT,
        1,
        30,
        BigDecimal.ONE,
        basis,
        BigInteger.ZERO,
        RULE,
        "synthetic-assignment-v1",
        refs,
        "synthetic-rent-v1",
        null,
        null);
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  @Tag("AC-S2-F15-008-03")
  void supportedVersionReturnsAllExactTypedFieldsWithoutRoundingARepeatingFraction()
      throws Exception {
    var decoded = decoder.decode(line(basis(), references()));
    assertThat(decoded).isInstanceOf(InvoiceLineBasisDecoder.Available.class);
    var value = (InvoiceLineBasisDecoder.Available) decoded;
    assertThat(value.calculation().exactAmountVnd())
        .isEqualTo(new InvoiceLineBasisDecoder.Rational(BigInteger.ONE, BigInteger.valueOf(3)));
    assertThat(value.calculation().quantity()).isEqualByComparingTo("1");
    assertThat(value.calculation().unitRateVnd()).isEqualByComparingTo("10");
    assertThat(value.calculation().periodStart()).isEqualTo(Instant.parse("2026-10-31T17:00:00Z"));
    assertThat(value.calculation().roomBillableNights()).isNull();
    assertThat(value.sourceReferences())
        .containsExactly(
            new InvoiceLineBasisDecoder.SourceReference(
                InvoiceLineBasisDecoder.SourceKind.RENT_PRICE, source, "synthetic-rent-v1"));
    assertThatExceptionOfType(UnsupportedOperationException.class)
        .isThrownBy(() -> value.sourceReferences().clear());
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  @Tag("AC-S2-F15-008-03")
  void legacyAndUnknownFormatsRemainTypedUnavailableWithoutInventingFacts() throws Exception {
    assertThat(decoder.decode(line("{}", "{}")))
        .isInstanceOf(InvoiceLineBasisDecoder.Unavailable.class);
    assertThat(
            decoder.decode(line(basis().replace("CALCULATION-v1", "CALCULATION-v2"), references())))
        .isInstanceOf(InvoiceLineBasisDecoder.Unavailable.class);
  }

  private String basis(Map<String, Object> calculation, BillingIssueRecord.Kind kind)
      throws Exception {
    return json.writeValueAsString(
        Map.of(
            "version",
            "F15-LINE-CALCULATION-v1",
            "roomId",
            room.toString(),
            "roomTypeId",
            type.toString(),
            "serviceMonth",
            "2026-11-01",
            "kind",
            kind.name(),
            "calculation",
            calculation));
  }

  private BillingIssueRecord.Line line(
      BillingIssueRecord.Kind kind,
      BigDecimal quantity,
      BigInteger amount,
      String basis,
      String refs) {
    return new BillingIssueRecord.Line(
        UUID.randomUUID(),
        room,
        type,
        LocalDate.of(2026, 11, 1),
        kind,
        1,
        30,
        quantity,
        basis,
        amount,
        RULE,
        "synthetic-assignment-v1",
        refs,
        kind == BillingIssueRecord.Kind.RENT ? "synthetic-rent-v1" : null,
        kind == BillingIssueRecord.Kind.RENT ? null : "synthetic-reading-v1",
        kind == BillingIssueRecord.Kind.RENT ? null : "synthetic-tariff-v1");
  }

  private void unavailable(BillingIssueRecord.Line row) {
    assertThat(decoder.decode(row)).isInstanceOf(InvoiceLineBasisDecoder.Unavailable.class);
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  @Tag("AC-S2-F15-008-03")
  void stableSourceIdentityMustMatchTheActualRetainedRow() throws Exception {
    for (var changed :
        List.of(
            basis().replace(room.toString(), UUID.randomUUID().toString()),
            basis().replace(type.toString(), UUID.randomUUID().toString()),
            basis().replace("2026-11-01\"", "2026-10-01\""),
            basis().replace("\"kind\":\"RENT\"", "\"kind\":\"WATER\""))) {
      assertThat(decoder.decode(line(changed, references())))
          .isEqualTo(
              new InvoiceLineBasisDecoder.Unavailable(
                  InvoiceLineBasisDecoder.Problem.IDENTITY_MISMATCH));
    }
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  @Tag("AC-S2-F15-008-03")
  void closedVersionedObjectsRejectDuplicateUnknownAndTrailingDataWithoutPrivatePayload()
      throws Exception {
    var fields = calculation();
    fields.put("privateEvidence", "private-token-must-not-escape");
    for (var bad :
        List.of(
            "{",
            basis() + " {}",
            basis(fields, BillingIssueRecord.Kind.RENT),
            basis().substring(0, basis().length() - 1)
                + ",\"version\":\"F15-LINE-CALCULATION-v1\"}")) {
      var result = decoder.decode(line(bad, references()));
      assertThat(result).isInstanceOf(InvoiceLineBasisDecoder.Unavailable.class);
      assertThat(result.toString()).doesNotContain("private-token-must-not-escape");
    }
    var missing = calculation();
    missing.remove("roomConsumption");
    unavailable(line(basis(missing, BillingIssueRecord.Kind.RENT), references()));
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  @Tag("AC-S2-F15-008-03")
  void exactRentBindingRejectsApproximationAndPreservesTheAllocatedRoundingUnit() throws Exception {
    var half = calculation();
    half.put("unitRateVnd", "15.000000");
    half.put("exactAmountVnd", Map.of("numerator", "1", "denominator", "2"));
    half.put("roundingAdjustmentVnd", "1");
    var row =
        line(
            BillingIssueRecord.Kind.RENT,
            BigDecimal.ONE,
            BigInteger.ONE,
            basis(half, BillingIssueRecord.Kind.RENT),
            references());
    assertThat(decoder.decode(row)).isInstanceOf(InvoiceLineBasisDecoder.Available.class);
    unavailable(line(basis(half, BillingIssueRecord.Kind.RENT), references()));
    var approximated = calculation();
    approximated.put("exactAmountVnd", Map.of("numerator", "333333", "denominator", "1000000"));
    unavailable(line(basis(approximated, BillingIssueRecord.Kind.RENT), references()));
    var wrongRate = calculation();
    wrongRate.put("unitRateVnd", "10.000001");
    unavailable(line(basis(wrongRate, BillingIssueRecord.Kind.RENT), references()));
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  @Tag("AC-S2-F15-008-03")
  void utilityShareBindsFullRoomDenominatorAndExactRetainedAmount() throws Exception {
    var fields = calculation();
    fields.put("unit", "m3");
    fields.put("quantity", "2");
    fields.put("unitRateVnd", "1");
    fields.put("roomBillableNights", 3);
    fields.put("roomConsumption", "2.000000");
    fields.put("roundedRoomChargeVnd", "2");
    fields.put("exactAmountVnd", Map.of("numerator", "2", "denominator", "3"));
    fields.put("roundingAdjustmentVnd", "1");
    var row =
        line(
            BillingIssueRecord.Kind.WATER,
            new BigDecimal("2"),
            BigInteger.ONE,
            basis(fields, BillingIssueRecord.Kind.WATER),
            references());
    assertThat(decoder.decode(row)).isInstanceOf(InvoiceLineBasisDecoder.Available.class);
    fields.put("roomBillableNights", 2);
    unavailable(
        line(
            BillingIssueRecord.Kind.WATER,
            new BigDecimal("2"),
            BigInteger.ONE,
            basis(fields, BillingIssueRecord.Kind.WATER),
            references()));
    fields.put("roomBillableNights", 0);
    unavailable(
        line(
            BillingIssueRecord.Kind.WATER,
            new BigDecimal("2"),
            BigInteger.ONE,
            basis(fields, BillingIssueRecord.Kind.WATER),
            references()));
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  @Tag("AC-S2-F15-008-03")
  void explicitZeroTariffAndMaximumExactQuantityStayDistinctFromUnavailable() throws Exception {
    var fields = calculation();
    fields.put("unit", "m3");
    fields.put("quantity", "999999999999.999999");
    fields.put("unitRateVnd", "0");
    fields.put("roomBillableNights", 3);
    fields.put("roomConsumption", "999999999999.999999");
    fields.put("roundedRoomChargeVnd", "0");
    fields.put("exactAmountVnd", Map.of("numerator", "0", "denominator", "1"));
    var row =
        line(
            BillingIssueRecord.Kind.WATER,
            new BigDecimal("999999999999.999999"),
            BigInteger.ZERO,
            basis(fields, BillingIssueRecord.Kind.WATER),
            references());
    assertThat(decoder.decode(row)).isInstanceOf(InvoiceLineBasisDecoder.Available.class);
    fields.put("unit", "kWh");
    unavailable(
        line(
            BillingIssueRecord.Kind.WATER,
            new BigDecimal("999999999999.999999"),
            BigInteger.ZERO,
            basis(fields, BillingIssueRecord.Kind.WATER),
            references()));
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  @Tag("AC-S2-F15-008-03")
  void numericPrecisionRationalAndMonthBoundariesAreNeverCoercedOrDefaulted() throws Exception {
    var mutations =
        List.<Map.Entry<String, Object>>of(
            Map.entry("quantity", "0.0000001"),
            Map.entry("unitRateVnd", "1000000000000"),
            Map.entry("residentBillableNights", 1.5),
            Map.entry("actualMonthDays", 31),
            Map.entry("roundingAdjustmentVnd", "2"),
            Map.entry("exactAmountVnd", Map.of("numerator", "1", "denominator", "0")),
            Map.entry("exactAmountVnd", Map.of("numerator", "1".repeat(129), "denominator", "3")),
            Map.entry("periodStart", "2026-11-01T00:00:00"),
            Map.entry("periodStart", "2026-10-31T17:00:00.1234567Z"),
            Map.entry("periodStart", "2026-10-31T16:59:59Z"),
            Map.entry("periodEnd", "2026-12-01T17:00:00Z"));
    for (var mutation : mutations) {
      var fields = calculation();
      fields.put(mutation.getKey(), mutation.getValue());
      unavailable(line(basis(fields, BillingIssueRecord.Kind.RENT), references()));
    }
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  @Tag("AC-S2-F15-008-03")
  void sourceReferencesAcceptOnlyTheOfferedKindsUuidIdentityAndClosedRevisionFields()
      throws Exception {
    for (var kind : InvoiceLineBasisDecoder.SourceKind.values()) {
      var refs =
          refs(Map.of("kind", kind.name(), "resourceId", source.toString(), "revision", "x"));
      assertThat(decoder.decode(line(basis(), refs)))
          .isInstanceOf(InvoiceLineBasisDecoder.Available.class);
    }
    for (var bad :
        List.of(
            Map.<String, Object>of(
                "kind", "PROFILE", "resourceId", source.toString(), "revision", "x"),
            Map.<String, Object>of(
                "kind", "READING", "resourceId", "https://private.invalid/file", "revision", "x"),
            Map.<String, Object>of(
                "kind", "READING", "resourceId", source.toString(), "revision", " "),
            Map.<String, Object>of(
                "kind", "READING", "resourceId", source.toString(), "revision", "x".repeat(129)),
            Map.<String, Object>of(
                "kind",
                "READING",
                "resourceId",
                source.toString(),
                "revision",
                "x",
                "rawEvidence",
                "private-token"))) unavailable(line(basis(), refs(bad)));
    var unicode = "😀".repeat(128);
    var decoded =
        decoder.decode(
            line(
                basis(),
                refs(
                    Map.of(
                        "kind", "READING", "resourceId", source.toString(), "revision", unicode))));
    assertThat(decoded).isInstanceOf(InvoiceLineBasisDecoder.Available.class);
    unavailable(
        line(
            basis(),
            json.writeValueAsString(
                Map.of(
                    "version", "F15-LINE-SOURCE-REFERENCES-v1", "sourceReferences", List.of()))));
  }

  private String refs(Map<String, Object> source) throws Exception {
    return json.writeValueAsString(
        Map.of("version", "F15-LINE-SOURCE-REFERENCES-v1", "sourceReferences", List.of(source)));
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  @Tag("AC-S2-F15-008-03")
  void excessiveRetainedInputIsTypedUnavailableAndTheOriginalLineIsUnchanged() throws Exception {
    var retained = line("{\"padding\":\"" + "é".repeat(2621441) + "\"}", references());
    var original = retained.exactBasisJson();
    unavailable(retained);
    assertThat(retained.exactBasisJson()).isEqualTo(original);
    assertThat(retained.roundedAmount()).isZero();
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  @Tag("AC-S2-F15-008-03")
  void multiByteUtf8ByteLengthBoundaryMatchesExactLimitWithoutOverCounting() throws Exception {
    var refs = references();
    int refsBytes = refs.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
    String wrapper = "{\"version\":\"F15-LINE-CALCULATION-v0\",\"p\":\"\"}";
    int available = 5242880 - refsBytes - wrapper.length();

    // 2-byte UTF-8 ("é") right at MAX_BYTES -> reaches version check (UNSUPPORTED_FORMAT).
    int twoByteCount = available / 2;
    String twoBytePad = "é".repeat(twoByteCount) + (available % 2 == 1 ? "a" : "");
    assertThat(
            decoder.decode(
                line(
                    "{\"version\":\"F15-LINE-CALCULATION-v0\",\"p\":\"" + twoBytePad + "\"}",
                    refs)))
        .isEqualTo(
            new InvoiceLineBasisDecoder.Unavailable(
                InvoiceLineBasisDecoder.Problem.UNSUPPORTED_FORMAT));
    // 2-byte UTF-8 one byte over MAX_BYTES -> INVALID_BASIS.
    assertThat(
            decoder.decode(
                line(
                    "{\"version\":\"F15-LINE-CALCULATION-v0\",\"p\":\"" + twoBytePad + "a\"}",
                    refs)))
        .isEqualTo(
            new InvoiceLineBasisDecoder.Unavailable(InvoiceLineBasisDecoder.Problem.INVALID_BASIS));

    // 3-byte UTF-8 ("中") right at MAX_BYTES and one byte over.
    int threeByteCount = available / 3;
    String threeBytePad = "中".repeat(threeByteCount) + "a".repeat(available % 3);
    assertThat(
            decoder.decode(
                line(
                    "{\"version\":\"F15-LINE-CALCULATION-v0\",\"p\":\"" + threeBytePad + "\"}",
                    refs)))
        .isEqualTo(
            new InvoiceLineBasisDecoder.Unavailable(
                InvoiceLineBasisDecoder.Problem.UNSUPPORTED_FORMAT));
    assertThat(
            decoder.decode(
                line(
                    "{\"version\":\"F15-LINE-CALCULATION-v0\",\"p\":\"" + threeBytePad + "a\"}",
                    refs)))
        .isEqualTo(
            new InvoiceLineBasisDecoder.Unavailable(InvoiceLineBasisDecoder.Problem.INVALID_BASIS));

    // 4-byte UTF-8 surrogate pair ("😀") right at MAX_BYTES and one byte over.
    int fourByteCount = available / 4;
    String fourBytePad = "😀".repeat(fourByteCount) + "a".repeat(available % 4);
    assertThat(
            decoder.decode(
                line(
                    "{\"version\":\"F15-LINE-CALCULATION-v0\",\"p\":\"" + fourBytePad + "\"}",
                    refs)))
        .isEqualTo(
            new InvoiceLineBasisDecoder.Unavailable(
                InvoiceLineBasisDecoder.Problem.UNSUPPORTED_FORMAT));
    assertThat(
            decoder.decode(
                line(
                    "{\"version\":\"F15-LINE-CALCULATION-v0\",\"p\":\"" + fourBytePad + "a\"}",
                    refs)))
        .isEqualTo(
            new InvoiceLineBasisDecoder.Unavailable(InvoiceLineBasisDecoder.Problem.INVALID_BASIS));

    // Lone surrogates count as 1 byte in String.getBytes(UTF_8).
    String lonePad = "\uD800".repeat(available / 2) + "a".repeat(available - available / 2);
    assertThat(
            decoder.decode(
                line("{\"version\":\"F15-LINE-CALCULATION-v0\",\"p\":\"" + lonePad + "\"}", refs)))
        .isEqualTo(
            new InvoiceLineBasisDecoder.Unavailable(
                InvoiceLineBasisDecoder.Problem.UNSUPPORTED_FORMAT));
    assertThat(
            decoder.decode(
                line("{\"version\":\"F15-LINE-CALCULATION-v0\",\"p\":\"" + lonePad + "a\"}", refs)))
        .isEqualTo(
            new InvoiceLineBasisDecoder.Unavailable(InvoiceLineBasisDecoder.Problem.INVALID_BASIS));
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  @Tag("AC-S2-F15-008-03")
  void moneyPatternRejectsLeadingZeroAndExcessiveDigits() throws Exception {
    var badLeadingZero = calculation();
    badLeadingZero.put("roundingAdjustmentVnd", "00");
    unavailable(line(basis(badLeadingZero, BillingIssueRecord.Kind.RENT), references()));
    var badOverflow = calculation();
    badOverflow.put("unit", "m3");
    badOverflow.put("quantity", "1");
    badOverflow.put("unitRateVnd", "1");
    badOverflow.put("roomBillableNights", 1);
    badOverflow.put("roomConsumption", "1");
    badOverflow.put("roundedRoomChargeVnd", "1" + "0".repeat(28));
    unavailable(line(basis(badOverflow, BillingIssueRecord.Kind.WATER), references()));
  }
}
