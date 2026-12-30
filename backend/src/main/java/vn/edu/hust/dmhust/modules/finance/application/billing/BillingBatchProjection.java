package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectReader;
import vn.edu.hust.dmhust.modules.finance.application.port.read.BillingBatchReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.BillingIssueSelectionReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord;

/**
 * Pure projection of a retained batch (§3): {@code stale} when the current selection revision is
 * not the one prepared; {@code ready} when not stale and every case is a complete preview or an
 * already completed result. Lines, total and reasons come from each case's current revision.
 * Nothing is recalculated; a retained value that cannot be read fails, never defaults.
 */
public final class BillingBatchProjection {
  private final ObjectReader tree;
  private final ObjectReader line;
  private final InvoiceLineBasisDecoder decoder;

  public BillingBatchProjection(ObjectMapper json) {
    tree =
        Objects.requireNonNull(json)
            .readerFor(JsonNode.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
    line =
        json.readerFor(BillingIssueRecord.Line.class)
            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
    decoder = new InvoiceLineBasisDecoder(json);
  }

  // TRACE: US-S2-F15-006 AC-S2-F15-006-02 AC-S2-F15-006-04
  public BillingBatchResult project(BillingBatchReadRepository.Batch batch) {
    var selections = new ArrayList<BillingIssueSelectionReadRepository.Selection>();
    var cases = new ArrayList<BillingBatchResult.Case>();
    boolean allReady = true;
    for (var c : batch.cases()) {
      var state = BillingIssueSelectionReadRepository.State.valueOf(c.state());
      if (state == BillingIssueSelectionReadRepository.State.MISSING)
        throw new IllegalStateException("A retained result cannot be missing");
      selections.add(
          new BillingIssueSelectionReadRepository.Selection(
              c.studentAccountId(),
              batch.billingMonth(),
              state,
              c.resultId(),
              c.revision(),
              c.currentRevisionId(),
              c.invoiceId(),
              c.originalTotal(),
              c.originalDueDate(),
              c.issuedAt()));
      var projected = project(c, state);
      cases.add(projected);
      // A reopened preview keeps its original invoice: it is corrected by adjustment, never
      // issued again as an original, so the batch cannot be issued.
      if (state == BillingIssueSelectionReadRepository.State.PREVIEW
          && (!projected.complete() || c.invoiceId() != null)) allReady = false;
    }
    boolean stale = !ManageBillingIssueHandler.batchRevision(selections).equals(batch.revision());
    return new BillingBatchResult(
        batch.id(),
        batch.billingMonth(),
        batch.revision(),
        batch.preparedAt(),
        stale,
        !stale && allReady,
        cases);
  }

  private BillingBatchResult.Case project(
      BillingBatchReadRepository.Case c, BillingIssueSelectionReadRepository.State state) {
    JsonNode coverage = read(c.coverageJson());
    var complete = coverage.get("complete");
    if (complete == null || !complete.isBoolean())
      throw new IllegalStateException("Missing explicit source completeness");
    var reasons = new TreeSet<String>();
    var listed = coverage.get("reasons");
    if (listed != null) {
      if (!listed.isArray()) throw new IllegalStateException("Invalid source reasons");
      var known = EnumSet.noneOf(SourceProblem.class);
      for (var reason : listed) {
        if (!reason.isString()) throw new IllegalStateException("Invalid source reason");
        try {
          known.add(SourceProblem.valueOf(reason.stringValue()));
        } catch (IllegalArgumentException unknown) {
          throw new IllegalStateException("Unknown source reason", unknown);
        }
      }
      known.forEach(r -> reasons.add(r.name()));
    }
    if (complete.booleanValue() != reasons.isEmpty())
      throw new IllegalStateException("Contradictory source coverage");
    if (state != BillingIssueSelectionReadRepository.State.PREVIEW && !complete.booleanValue())
      throw new IllegalStateException("Completed result has incomplete source");
    // A reopened result is a PREVIEW that keeps its original invoice; ISSUED always has one and
    // NO_CHARGE never does.
    if ((state == BillingIssueSelectionReadRepository.State.ISSUED && c.invoiceId() == null)
        || (state == BillingIssueSelectionReadRepository.State.NO_CHARGE && c.invoiceId() != null))
      throw new IllegalStateException("Inconsistent original invoice");
    JsonNode basis = read(c.basisJson());
    var lines = new ArrayList<BillingBatchResult.Line>();
    var sum = BigInteger.ZERO;
    var retained = basis.get("lines");
    if (retained == null || !retained.isArray())
      throw new IllegalStateException("Retained basis has no line list");
    for (var node : retained) {
      BillingIssueRecord.Line original;
      try {
        original = line.readValue(node);
      } catch (JacksonException | IllegalArgumentException invalid) {
        throw new IllegalStateException("Unreadable retained line", invalid);
      }
      if (!(decoder.decode(original) instanceof InvoiceLineBasisDecoder.Available available))
        throw new IllegalStateException("Retained line explanation is unavailable");
      lines.add(new BillingBatchResult.Line(original, available));
      sum = sum.add(original.roundedAmount());
    }
    var total = basis.get("totalVnd");
    if (total == null || !total.isString() || !new BigInteger(total.stringValue()).equals(sum))
      throw new IllegalStateException("Unreconciled retained basis total");
    if (state == BillingIssueSelectionReadRepository.State.NO_CHARGE && sum.signum() != 0)
      throw new IllegalStateException("No-charge result with a charge");
    if (state == BillingIssueSelectionReadRepository.State.ISSUED && !sum.equals(c.originalTotal()))
      throw new IllegalStateException("Issued result differs from its original invoice");
    return new BillingBatchResult.Case(
        c.studentAccountId(),
        c.resultId(),
        state.name(),
        c.currentRevisionId(),
        complete.booleanValue(),
        lines,
        complete.booleanValue() ? sum : null,
        List.copyOf(reasons));
  }

  private JsonNode read(String text) {
    JsonNode value;
    try {
      value = tree.readValue(text);
    } catch (JacksonException invalid) {
      throw new IllegalStateException("Unreadable retained batch JSON", invalid);
    }
    if (value == null || !value.isObject())
      throw new IllegalStateException("Retained batch JSON must be an object");
    return value;
  }
}
