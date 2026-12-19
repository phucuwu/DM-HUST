package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;

/** Stable binding of actual sources, coverage and exact charge lines, excluding new effect IDs. */
public final class MonthlyChargeBasis {
  private static final String VERSION = "F15-SOURCE-ADMISSION-v1";

  public record Proof(String fingerprint, String previewJson, BigInteger total, boolean complete) {}

  private final ObjectReader reader;
  private final ObjectWriter writer;

  public MonthlyChargeBasis(ObjectMapper json) {
    reader =
        Objects.requireNonNull(json)
            .readerFor(JsonNode.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
    writer = json.writer();
  }

  // TRACE: US-S2-F15-006 AC-S2-F15-006-02 AC-S2-F15-006-03 AC-S2-F15-006-04
  public Proof evaluate(MonthlyChargeAdmission.Calculation calculation) {
    var source = object(calculation.sourceBasisJson());
    var coverage = object(calculation.coverageJson());
    var complete = coverage.get("complete");
    if (complete == null || !complete.isBoolean())
      throw new IllegalArgumentException(
          "Server source coverage requires an explicit completeness value");
    var reasons = coverage.get("reasons");
    if (reasons != null) {
      if (!reasons.isArray()) throw new IllegalArgumentException("Source reasons must be an array");
      var known =
          EnumSet.noneOf(vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem.class);
      for (var reason : reasons) {
        if (!reason.isString()) throw new IllegalArgumentException("Source reason must be text");
        known.add(
            vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem.valueOf(
                reason.stringValue()));
      }
      if (complete.booleanValue() != known.isEmpty())
        throw new IllegalArgumentException("Source completeness contradicts its reasons");
    }
    var lines = new ArrayList<String>();
    var total = BigInteger.ZERO;
    for (var l : calculation.lines()) {
      total = total.add(l.roundedAmount());
      if (total.compareTo(BigInteger.TEN.pow(28)) >= 0)
        throw new IllegalArgumentException("Server charge total exceeds NUMERIC(28,0)");
      lines.add(
          digest(
              "F15-CHARGE-LINE:v1",
              List.of(
                  l.roomId().toString(),
                  l.roomTypeId().toString(),
                  l.serviceMonth().toString(),
                  l.kind().name(),
                  Integer.toString(l.nights()),
                  Integer.toString(l.monthDays()),
                  l.quantity().stripTrailingZeros().toPlainString(),
                  canonical(object(l.exactBasisJson())),
                  l.roundedAmount().toString(),
                  l.roundingRuleVersion(),
                  l.assignmentRevision(),
                  canonical(object(l.basisRefsJson())),
                  optional(l.rentRevision()),
                  optional(l.readingRevision()),
                  optional(l.tariffRevision()))));
    }
    Collections.sort(lines);
    var values =
        new ArrayList<>(
            List.of(
                calculation.studentId().toString(),
                calculation.month().toString(),
                canonical(source),
                canonical(coverage),
                total.toString()));
    values.addAll(lines);
    var fingerprint = digest(VERSION, values);
    var preview =
        writer.writeValueAsString(
            Map.of(
                "version",
                VERSION,
                "sourceFingerprint",
                fingerprint,
                "sources",
                source,
                "lines",
                calculation.lines(),
                "totalVnd",
                total.toString()));
    return new Proof(fingerprint, preview, total, complete.booleanValue());
  }

  // TRACE: US-S2-F15-006 AC-S2-F15-006-02 AC-S2-F15-006-04
  public boolean matches(String retainedBasis, Proof actual) {
    var saved = object(retainedBasis);
    var version = saved.get("version");
    var fingerprint = saved.get("sourceFingerprint");
    return version != null
        && version.isString()
        && VERSION.equals(version.stringValue())
        && fingerprint != null
        && fingerprint.isString()
        && actual.fingerprint().equals(fingerprint.stringValue());
  }

  // TRACE: US-S2-F15-006 AC-S2-F15-006-02 AC-S2-F15-006-04
  public boolean sameCoverage(String retained, String actual) {
    return canonical(object(retained)).equals(canonical(object(actual)));
  }

  private JsonNode object(String value) {
    JsonNode result = reader.readValue(value);
    if (result == null || !result.isObject())
      throw new IllegalArgumentException("Charge basis must be a JSON object");
    return result;
  }

  private String canonical(JsonNode value) {
    if (value.isObject()) {
      var fields = new ArrayList<String>();
      for (var key : new TreeSet<>(value.propertyNames()))
        fields.add(writer.writeValueAsString(key) + ":" + canonical(value.get(key)));
      return "{" + String.join(",", fields) + "}";
    }
    if (value.isArray()) {
      var items = new ArrayList<String>();
      for (var item : value) items.add(canonical(item));
      return "[" + String.join(",", items) + "]";
    }
    return value.isNumber()
        ? value.decimalValue().stripTrailingZeros().toPlainString()
        : value.toString();
  }

  private static String optional(String value) {
    return value == null ? "N" : "S" + value;
  }

  static String digest(String prefix, List<String> values) {
    var text = new StringBuilder(prefix);
    for (var value : values) text.append('\n').append(value.length()).append(':').append(value);
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256")
                  .digest(text.toString().getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 unavailable", e);
    }
  }
}
