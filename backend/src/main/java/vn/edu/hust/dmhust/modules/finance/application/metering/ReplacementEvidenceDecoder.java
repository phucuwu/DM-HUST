package vn.edu.hust.dmhust.modules.finance.application.metering;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;

/** Decodes retained v1 replacement observations after the caller verifies evidence metadata. */
public final class ReplacementEvidenceDecoder {
  public record Proof(
      UUID evidenceId,
      UUID oldMeterId,
      UUID newMeterId,
      Instant boundary,
      BigDecimal oldFinal,
      BigDecimal newOpening,
      String oldUnit,
      String newUnit,
      String reason) {}

  private static final Set<String> ROOT =
      Set.of("version", "oldMeterId", "newMeterId", "effectiveBoundary", "observations", "reason");
  private static final Set<String> OBSERVATION =
      Set.of("meterId", "observedAt", "registerValue", "unit");
  private static final List<String> HEADER =
      List.of(
          "version",
          "oldMeterId",
          "newMeterId",
          "effectiveBoundary",
          "oldFinalObservedAt",
          "oldFinalRegisterValue",
          "oldFinalUnit",
          "newOpeningObservedAt",
          "newOpeningRegisterValue",
          "newOpeningUnit",
          "reason");
  private final ObjectReader reader;

  public ReplacementEvidenceDecoder(ObjectMapper json) {
    reader =
        Objects.requireNonNull(json)
            .readerFor(JsonNode.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01 AC-S2-F15-002-06
  public Optional<Proof> decode(FinanceEvidence evidence) {
    if (evidence.kind() != FinanceEvidence.Kind.REPLACEMENT) return Optional.empty();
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

  private Proof json(UUID id, String source) {
    JsonNode root = reader.readValue(source);
    object(root, ROOT);
    var observations = root.get("observations");
    if (!observations.isArray() || observations.size() != 2)
      throw new IllegalArgumentException("Two replacement observations required");
    var old = observations.get(0);
    var next = observations.get(1);
    object(old, OBSERVATION);
    object(next, OBSERVATION);
    return proof(
        id,
        text(root, "version"),
        text(root, "oldMeterId"),
        text(root, "newMeterId"),
        text(root, "effectiveBoundary"),
        text(old, "meterId"),
        text(old, "observedAt"),
        text(old, "registerValue"),
        text(old, "unit"),
        text(next, "meterId"),
        text(next, "observedAt"),
        text(next, "registerValue"),
        text(next, "unit"),
        text(root, "reason"));
  }

  private Proof csv(UUID id, String source) throws MeterReadingCsvParser.InvalidCsv {
    var rows = MeterReadingCsvParser.records(source);
    if (rows.size() != 2
        || !rows.getFirst().equals(HEADER)
        || rows.getLast().size() != HEADER.size())
      throw new IllegalArgumentException("Invalid replacement CSV schema");
    var row = rows.getLast();
    return proof(
        id,
        row.get(0),
        row.get(1),
        row.get(2),
        row.get(3),
        row.get(1),
        row.get(4),
        row.get(5),
        row.get(6),
        row.get(2),
        row.get(7),
        row.get(8),
        row.get(9),
        row.get(10));
  }

  private Proof proof(
      UUID id,
      String version,
      String oldMeter,
      String newMeter,
      String boundary,
      String oldObservationMeter,
      String oldObserved,
      String oldValue,
      String oldUnit,
      String newObservationMeter,
      String newObserved,
      String newValue,
      String newUnit,
      String reason) {
    if (!version.equals("v1")
        || reason.isBlank()
        || reason.codePointCount(0, reason.length()) > 1000)
      throw new IllegalArgumentException("Unsupported replacement proof");
    var oldId = MeterReadingInput.uuid(oldMeter);
    var newId = MeterReadingInput.uuid(newMeter);
    var at = MeterReadingInput.observed(boundary);
    if (oldId.equals(newId)
        || !oldId.equals(MeterReadingInput.uuid(oldObservationMeter))
        || !newId.equals(MeterReadingInput.uuid(newObservationMeter))
        || !at.equals(MeterReadingInput.observed(oldObserved))
        || !at.equals(MeterReadingInput.observed(newObserved))
        || oldUnit.isBlank()
        || newUnit.isBlank())
      throw new IllegalArgumentException("Replacement observation identity or boundary mismatch");
    return new Proof(
        id,
        oldId,
        newId,
        at,
        MeterReadingInput.quantity(oldValue),
        MeterReadingInput.quantity(newValue),
        oldUnit,
        newUnit,
        reason);
  }

  private static void object(JsonNode node, Set<String> fields) {
    if (node == null || !node.isObject() || !new HashSet<>(node.propertyNames()).equals(fields))
      throw new IllegalArgumentException("Missing or unexpected replacement proof field");
  }

  private static String text(JsonNode node, String field) {
    var value = node.get(field);
    if (value == null || !value.isString())
      throw new IllegalArgumentException("Replacement proof field requires text");
    return value.stringValue();
  }
}
