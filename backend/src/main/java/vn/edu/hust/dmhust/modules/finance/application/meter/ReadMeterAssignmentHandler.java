package vn.edu.hust.dmhust.modules.finance.application.meter;

import java.util.*;
import java.util.function.Supplier;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.MeterAssignmentReadRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

/** Finance-only assignment queries across buildings, including retained revision history. */
public final class ReadMeterAssignmentHandler {
  private final FinanceActorGuard actors;
  private final MeterAssignmentReadRepository assignments;

  public ReadMeterAssignmentHandler(
      FinanceActorGuard actors, MeterAssignmentReadRepository assignments) {
    this.actors = Objects.requireNonNull(actors);
    this.assignments = Objects.requireNonNull(assignments);
  }

  // TRACE: AC-S2-F15-002-01 AC-S2-F15-002-08 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  public Optional<MeterAssignmentReadRepository.Current> find(UUID assignmentId) {
    actors.requireRead(Operation.FINANCE_METER_READ);
    return assignments.find(Objects.requireNonNull(assignmentId));
  }

  // TRACE: AC-S2-F15-002-01 AC-S2-F15-002-08 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  public Optional<MeterAssignmentReadRepository.Page> history(
      UUID assignmentId, int page, int size) {
    actors.requireRead(Operation.FINANCE_METER_READ);
    validatePage(page, size);
    return assignments.history(Objects.requireNonNull(assignmentId), page, size);
  }

  // TRACE: AC-S2-F15-002-01 AC-S2-F15-002-08 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  public Optional<MeterAssignmentReadRepository.MeterPage> forMeter(
      UUID meterId, int page, int size) {
    actors.requireRead(Operation.FINANCE_METER_READ);
    validatePage(page, size);
    return assignments.forMeter(Objects.requireNonNull(meterId), page, size);
  }

  public record MeterQuery(UUID meterId, int page, int size, String sort) {}

  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-01 AC-S2-F15-002-08
  public Optional<MeterAssignmentReadRepository.MeterPage> forMeter(Supplier<MeterQuery> query) {
    actors.requireRead(Operation.FINANCE_METER_READ);
    var value = Objects.requireNonNull(query.get());
    validatePage(value.page(), value.size());
    return assignments.forMeter(
        Objects.requireNonNull(value.meterId()), value.page(), value.size(), value.sort());
  }

  private static void validatePage(int page, int size) {
    if (page < 0 || size < 1 || size > 100)
      throw new IllegalArgumentException("Invalid assignment page");
  }
}
