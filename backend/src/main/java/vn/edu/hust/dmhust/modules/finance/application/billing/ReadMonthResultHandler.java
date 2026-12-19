package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.util.*;
import java.util.function.Supplier;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.MonthResultReadRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * Reads committed Finance results only; never calculates a missing result or invents completeness.
 */
public final class ReadMonthResultHandler {
  public record Detail(MonthResultReadRepository.Current current, boolean complete) {}

  public record Query(UUID id, int page, int size) {}

  private final FinanceActorGuard actors;
  private final MonthResultReadRepository results;
  private final ObjectReader json;

  public ReadMonthResultHandler(
      FinanceActorGuard actors, MonthResultReadRepository results, ObjectMapper mapper) {
    this.actors = Objects.requireNonNull(actors);
    this.results = Objects.requireNonNull(results);
    json =
        Objects.requireNonNull(mapper)
            .readerFor(JsonNode.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
  }

  // TRACE: US-S2-F15-001
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-006 AC-S2-F15-006-04
  public Detail detail(Supplier<UUID> input) {
    actors.requireRead(Operation.FINANCE_BILLING_READ);
    var id = Objects.requireNonNull(input.get());
    var current = results.find(id).orElseThrow(DomainException::notFound);
    if (!id.equals(current.id())
        || current.historyCount() < 1
        || current.studentAccountId() == null
        || current.billingMonth() == null
        || current.billingMonth().getDayOfMonth() != 1
        || current.currentRevision() == null
        || !current.state().equals(current.currentRevision().state()))
      throw new IllegalStateException("Inconsistent month result");
    validate(current.currentRevision());
    boolean issued = "ISSUED".equals(current.state());
    if ((issued && current.originalInvoiceId().isEmpty())
        || ("NO_CHARGE".equals(current.state()) && current.originalInvoiceId().isPresent()))
      throw new IllegalStateException("Inconsistent original invoice");
    JsonNode coverage = json.readValue(current.currentRevision().sourceCoverageJson());
    var complete = coverage == null ? null : coverage.get("complete");
    if (coverage == null || !coverage.isObject() || complete == null || !complete.isBoolean())
      throw new IllegalStateException("Missing explicit source completeness");
    var reasons = coverage.get("reasons");
    if (reasons != null) {
      if (!reasons.isArray()) throw new IllegalStateException("Invalid source reasons");
      var known =
          EnumSet.noneOf(vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem.class);
      for (var reason : reasons) {
        if (!reason.isString()) throw new IllegalStateException("Invalid source reason");
        try {
          known.add(
              vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem.valueOf(
                  reason.stringValue()));
        } catch (IllegalArgumentException invalid) {
          throw new IllegalStateException("Unknown source reason", invalid);
        }
      }
      if (complete.booleanValue() != known.isEmpty())
        throw new IllegalStateException("Contradictory source coverage");
    }
    if (!"PREVIEW".equals(current.state()) && !complete.booleanValue())
      throw new IllegalStateException("Completed result has incomplete source");
    return new Detail(current, complete.booleanValue());
  }

  // TRACE: US-S2-F15-001
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-006 AC-S2-F15-006-04
  public MonthResultReadRepository.Page history(Supplier<Query> input) {
    actors.requireRead(Operation.FINANCE_BILLING_READ);
    var query = Objects.requireNonNull(input.get());
    if (query.page() < 0 || query.size() < 1 || query.size() > 100)
      throw new IllegalArgumentException("Invalid history page");
    var page =
        results
            .history(Objects.requireNonNull(query.id()), query.page(), query.size())
            .orElseThrow(DomainException::notFound);
    if (!query.id().equals(page.resultId())
        || page.total() < 1
        || page.page() != query.page()
        || page.size() != query.size())
      throw new IllegalStateException("Invalid result history projection");
    long previous = 0;
    for (var revision : page.revisions()) {
      validate(revision);
      if (revision.revision() <= previous)
        throw new IllegalStateException("Unsorted result history");
      previous = revision.revision();
    }
    return page;
  }

  private static void validate(MonthResultReadRepository.Revision r) {
    if (r.id() == null
        || r.recordedAt() == null
        || r.revision() < 1
        || !Set.of("PREVIEW", "NO_CHARGE", "ISSUED").contains(r.state()))
      throw new IllegalStateException("Invalid retained result revision");
  }
}
