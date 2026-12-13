package vn.edu.hust.dmhust.modules.finance.application.metering;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.*;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingBatchPolicy.RolloverProof;

/**
 * Decodes the private v1 evidence document; upload metadata and permission are verified by caller.
 */
public final class RolloverEvidenceDecoder {
  private static final Set<String> ROOT =
      Set.of("version", "meterId", "registerLimit", "cycleCount", "observations", "reason");
  private static final Set<String> OBSERVATION = Set.of("observedAt", "registerValue");
  private static final List<String> HEADER =
      List.of(
          "version",
          "meterId",
          "registerLimit",
          "openingObservedAt",
          "openingRegisterValue",
          "closingObservedAt",
          "closingRegisterValue",
          "cycleCount",
          "reason");
  private final ObjectReader reader;

  public RolloverEvidenceDecoder(ObjectMapper json) {
    reader =
        json.readerFor(JsonNode.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-06
  public Optional<RolloverProof> decode(FinanceEvidence evidence) {
    if (evidence.kind() != FinanceEvidence.Kind.ROLLOVER) return Optional.empty();
    var text = new String(evidence.content(), StandardCharsets.UTF_8);
    if (text.startsWith("\uFEFF")) text = text.substring(1);
    if (text.indexOf('\0') >= 0) return Optional.empty();
    try {
      boolean json =
          evidence.mediaType().equals("application/json")
              || (evidence.mediaType().equals("text/plain") && text.stripLeading().startsWith("{"));
      return Optional.of(json ? json(evidence.id(), text) : csv(evidence.id(), text));
    } catch (JacksonException
        | IllegalArgumentException
        | MeterReadingCsvParser.InvalidCsv invalid) {
      return Optional.empty();
    }
  }

  private RolloverProof json(UUID id, String source) {
    JsonNode root = reader.readValue(source);
    object(root, ROOT);
    var cycle = root.get("cycleCount");
    if (!cycle.isIntegralNumber() || !BigInteger.ONE.equals(cycle.bigIntegerValue()))
      throw new IllegalArgumentException("Exactly one documented cycle is required");
    var observations = root.get("observations");
    if (!observations.isArray() || observations.size() != 2)
      throw new IllegalArgumentException("Two actual observations are required");
    var opening = observations.get(0);
    var closing = observations.get(1);
    object(opening, OBSERVATION);
    object(closing, OBSERVATION);
    return proof(
        id,
        text(root, "version"),
        text(root, "meterId"),
        text(root, "registerLimit"),
        text(opening, "observedAt"),
        text(opening, "registerValue"),
        text(closing, "observedAt"),
        text(closing, "registerValue"),
        "1",
        text(root, "reason"));
  }

  private RolloverProof csv(UUID id, String source) throws MeterReadingCsvParser.InvalidCsv {
    var rows = MeterReadingCsvParser.records(source);
    if (rows.size() != 2
        || !rows.getFirst().equals(HEADER)
        || rows.getLast().size() != HEADER.size())
      throw new IllegalArgumentException("Invalid rollover CSV schema");
    var row = rows.getLast();
    return proof(
        id,
        row.get(0),
        row.get(1),
        row.get(2),
        row.get(3),
        row.get(4),
        row.get(5),
        row.get(6),
        row.get(7),
        row.get(8));
  }

  private RolloverProof proof(
      UUID id,
      String version,
      String meter,
      String limit,
      String from,
      String open,
      String to,
      String close,
      String count,
      String reason) {
    if (!version.equals("v1") || !count.equals("1"))
      throw new IllegalArgumentException("Unsupported rollover document");
    return new RolloverProof(
        id,
        MeterReadingInput.uuid(meter),
        MeterReadingInput.observed(from),
        MeterReadingInput.observed(to),
        MeterReadingInput.quantity(open),
        MeterReadingInput.quantity(close),
        MeterReadingInput.quantity(limit),
        reason);
  }

  private void object(JsonNode node, Set<String> fields) {
    if (node == null || !node.isObject() || !new HashSet<>(node.propertyNames()).equals(fields))
      throw new IllegalArgumentException("Missing or unexpected proof field");
  }

  private String text(JsonNode node, String field) {
    var value = node.get(field);
    if (value == null || !value.isString())
      throw new IllegalArgumentException("Proof field requires text");
    return value.stringValue();
  }
}
