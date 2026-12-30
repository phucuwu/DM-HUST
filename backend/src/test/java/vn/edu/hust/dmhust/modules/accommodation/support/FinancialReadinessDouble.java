package vn.edu.hust.dmhust.modules.accommodation.support;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceReadinessChangeFeed;
import vn.edu.hust.dmhust.modules.finance.contract.FinancialReadiness;
import vn.edu.hust.dmhust.modules.finance.contract.FinancialReadinessQuery;
import vn.edu.hust.dmhust.modules.finance.contract.ReadinessBlock;
import vn.edu.hust.dmhust.modules.finance.contract.ReadinessEvent;
import vn.edu.hust.dmhust.modules.finance.contract.ReadinessPage;

/**
 * Test-scope double of Finance's readiness query (C-10), and of its change feed: it can fail, block
 * and answer for another revision at will. A student is not ready until a test says so. {@code
 * RealReadinessClearanceIT} uses the real ones.
 */
public class FinancialReadinessDouble
    implements FinancialReadinessQuery, FinanceReadinessChangeFeed {

  /** One call of the query. */
  public record Asked(UUID student, UUID stay, String revision, Instant from, Instant to) {}

  private final Map<UUID, Set<ReadinessBlock>> blocks = new HashMap<>();
  private final List<ReadinessEvent> events = new ArrayList<>();
  private final List<Asked> asked = new ArrayList<>();
  private String coveredRevision;
  private boolean failing;
  private RuntimeException refusal;

  public synchronized void reset() {
    blocks.clear();
    events.clear();
    asked.clear();
    coveredRevision = null;
    failing = false;
    refusal = null;
  }

  /** The student's readiness from now on; without a block the student is ready. */
  public synchronized void answer(UUID student, ReadinessBlock... now) {
    blocks.put(student, Set.of(now));
  }

  /** Every answer covers this stay revision, whatever was asked. */
  public synchronized void coverOnly(String revision) {
    coveredRevision = revision;
  }

  public synchronized void failing(boolean fail) {
    failing = fail;
  }

  /** Every question is refused, as C-10 v1 §2 refuses one before any effect. */
  public synchronized void refusing(boolean refuse) {
    refusal =
        refuse
            ? new IllegalArgumentException("The stay has no residency segment in the window")
            : null;
  }

  /** Every question is refused with this exception. */
  public synchronized void refusingWith(RuntimeException exception) {
    refusal = exception;
  }

  public synchronized List<Asked> asked() {
    return List.copyOf(asked);
  }

  /** Publishes a readiness change of the student. */
  public synchronized UUID change(UUID student) {
    UUID id = UUID.randomUUID();
    long position = events.size() + 1L;
    events.add(
        new ReadinessEvent(
            position,
            id.toString(),
            "FINANCIAL_READINESS_CHANGED",
            student,
            position,
            Instant.EPOCH,
            Optional.empty()));
    return id;
  }

  @Override
  public synchronized FinancialReadiness evaluate(
      UUID studentId,
      UUID stayId,
      String expectedStayRevision,
      Instant stayFrom,
      Instant stayToExclusive,
      BalanceReference reference) {
    if (failing) {
      throw new IllegalStateException("Finance is unavailable");
    }
    if (refusal != null) {
      throw refusal;
    }
    asked.add(new Asked(studentId, stayId, expectedStayRevision, stayFrom, stayToExclusive));
    Set<ReadinessBlock> now =
        blocks.getOrDefault(studentId, EnumSet.of(ReadinessBlock.UNRESOLVED_FINAL_CHARGES));
    return new FinancialReadiness(
        studentId,
        stayId,
        Optional.of(now.contains(ReadinessBlock.POSITIVE_POSTED_BALANCE)),
        !now.contains(ReadinessBlock.FINANCE_INCOMPLETE),
        !now.contains(ReadinessBlock.UNRESOLVED_FINAL_CHARGES),
        now,
        reference,
        0,
        Optional.of(coveredRevision == null ? expectedStayRevision : coveredRevision));
  }

  @Override
  public synchronized ReadinessPage readAfter(long position, int limit) {
    List<ReadinessEvent> page =
        events.stream().filter(e -> e.position() > position).limit(limit).toList();
    return new ReadinessPage(page, page.isEmpty() ? position : page.getLast().position());
  }

  /** The double in place of C's beans. */
  @TestConfiguration(proxyBeanMethods = false)
  public static class Config {
    @Bean
    @Primary
    FinancialReadinessDouble financialReadinessDouble() {
      return new FinancialReadinessDouble();
    }
  }
}
