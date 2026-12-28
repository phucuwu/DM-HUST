package vn.edu.hust.dmhust.modules.application.application.allocationqueue;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.application.application.port.read.AllocationQueueReadRepository;
import vn.edu.hust.dmhust.modules.application.application.port.read.QueueCandidateRow;
import vn.edu.hust.dmhust.modules.application.domain.Application;
import vn.edu.hust.dmhust.modules.application.domain.QueueCalculation;
import vn.edu.hust.dmhust.modules.application.domain.QueueEntry;
import vn.edu.hust.dmhust.modules.application.domain.QueueTrigger;
import vn.edu.hust.dmhust.modules.application.domain.repository.write.QueueCalculationWriteRepository;
import vn.edu.hust.dmhust.platform.audit.ActorType;
import vn.edu.hust.dmhust.platform.audit.AuditContext;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;

/**
 * Retains how each ranking was calculated (006-02, 006-05). The live queue is derived on read and
 * does not depend on these rows, so a late job never delays an allocation.
 */
@Service
public class ManageQueueCalculationHandler {

  private final QueueCalculationWriteRepository calculations;
  private final AllocationQueueReadRepository queue;
  private final AuditRecorder audit;
  private final TransactionTemplate transaction;
  private final Clock clock;

  public ManageQueueCalculationHandler(
      QueueCalculationWriteRepository calculations,
      AllocationQueueReadRepository queue,
      AuditRecorder audit,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.calculations = calculations;
    this.queue = queue;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  /**
   * Records the first ranking of up to {@code limit} intakes that are ready for it, with the system
   * as actor.
   *
   * @return how many intakes were due
   */
  // TRACE: US-S2-F13-006 AC-S2-F13-006-02
  public int rankDue(int limit) {
    Integer due =
        transaction.execute(status -> {
          Instant now = clock.instant();
          List<UUID> intakes = calculations.dueForInitialRanking(now, limit);
          for (UUID intake : intakes) {
            QueueCalculation first = calculate(intake, QueueTrigger.INITIAL_RANKING, now);
            if (calculations.create(first)) {
              audit.record(ranked(first));
            }
          }
          return intakes.size();
        });
    return due == null ? 0 : due;
  }

  /**
   * Records the ranking after a decision, in the deciding transaction, if the decision put the
   * application in the queue. Before the first ranking, and after allocation closes, it did not.
   */
  // TRACE: US-S2-F13-006 AC-S2-F13-006-05
  // TRACE: US-S2-F13-008 AC-S2-F13-008-06
  public void recordDecision(Application application, QueueTrigger trigger, Instant now) {
    QueueCalculation next = calculate(application.intakeId(), trigger, now);
    if (next.entries().stream().anyMatch(e -> e.applicationId().equals(application.id()))) {
      calculations.create(next);
    }
  }

  private QueueCalculation calculate(UUID intake, QueueTrigger trigger, Instant now) {
    List<QueueEntry> entries =
        queue.candidates(now).stream()
            .filter(c -> c.intakeId().equals(intake))
            .map(ManageQueueCalculationHandler::entry)
            .toList();
    String policy = calculations.policy(intake).orElseThrow();
    return QueueCalculation.of(now, trigger, intake, policy, entries);
  }

  private static QueueEntry entry(QueueCandidateRow c) {
    return new QueueEntry(
        c.applicationId(), c.revision(), c.score(), c.applicationTime(), c.reference());
  }

  private static AuditEntry ranked(QueueCalculation first) {
    return AuditEntry.withoutAccount(
            ActorType.SYSTEM,
            "INTAKE_RANKED",
            "INTAKE",
            first.intakeId().toString(),
            null,
            Map.of(
                "calculationId",
                first.id().toString(),
                "policy",
                first.policy(),
                "candidates",
                first.entries().size()))
        .withContext(new AuditContext("APPLICATION", "SYSTEM", null, null));
  }
}
