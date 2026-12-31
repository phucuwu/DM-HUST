package vn.edu.hust.dmhust.modules.accommodation.application.clearance;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.accommodation.application.AccommodationAudit;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ClearanceReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.residency.ResidencyLocks;
import vn.edu.hust.dmhust.modules.accommodation.domain.Clearance;
import vn.edu.hust.dmhust.modules.accommodation.domain.ClearanceBlock;
import vn.edu.hust.dmhust.modules.accommodation.domain.ClearanceEvaluation;
import vn.edu.hust.dmhust.modules.accommodation.domain.ClearanceReviewItem;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyStay;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.ClearanceReviewItemWriteRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.ClearanceWriteRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.FinanceFeedCheckpointWriteRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.ResidencyStayWriteRepository;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceReadinessChangeFeed;
import vn.edu.hust.dmhust.modules.finance.contract.FinancialReadiness;
import vn.edu.hust.dmhust.modules.finance.contract.FinancialReadinessQuery;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.finance.contract.ReadinessEvent;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;

/**
 * Evaluates clearances against Finance's readiness answer (US-S2-F14-006). It runs without a staff
 * member: a clearance becomes FINAL on its own when nothing blocks ([DEC3] BA-8), and a finance
 * change after that raises a review item and reopens nothing ([DEC2] BA-4). It never changes the
 * departure, the stay or any finance record.
 */
@Service
public class ManageClearanceHandler {

  private static final Logger LOG = LoggerFactory.getLogger(ManageClearanceHandler.class);

  /** The name of C's feed in {@code finance_feed_checkpoint}. */
  public static final String FEED = "FINANCE_READINESS";

  /** How long a PENDING clearance waits for a finance event before it is evaluated again. */
  static final Duration RECHECK_AFTER = Duration.ofHours(1);

  /** The students one sweep lists, or more when more were never evaluated. */
  private static final int SWEEP = 100;

  /** The events without effect passed at once: the most the feed gives. */
  private static final int PAGE = 100;

  private final FinancialReadinessQuery readiness;
  private final PostedBalanceQuery balances;
  private final FinanceReadinessChangeFeed feed;
  private final FinanceFeedCheckpointWriteRepository checkpoints;
  private final ResidencyLocks locks;
  private final ClearanceReadRepository reads;
  private final ResidencyStayWriteRepository stays;
  private final ClearanceWriteRepository clearances;
  private final ClearanceReviewItemWriteRepository items;
  private final AuditRecorder audit;

  public ManageClearanceHandler(
      FinancialReadinessQuery readiness,
      PostedBalanceQuery balances,
      FinanceReadinessChangeFeed feed,
      FinanceFeedCheckpointWriteRepository checkpoints,
      ResidencyLocks locks,
      ClearanceReadRepository reads,
      ResidencyStayWriteRepository stays,
      ClearanceWriteRepository clearances,
      ClearanceReviewItemWriteRepository items,
      AuditRecorder audit) {
    this.readiness = readiness;
    this.balances = balances;
    this.feed = feed;
    this.checkpoints = checkpoints;
    this.locks = locks;
    this.reads = reads;
    this.stays = stays;
    this.clearances = clearances;
    this.items = items;
    this.audit = audit;
  }

  /**
   * The students whose PENDING clearance is due, the longest waiting first. Everyone never
   * evaluated is listed; the clearances that stay blocked only fill the list up to {@link #SWEEP},
   * so that they are not all evaluated again every hour.
   */
  // TRACE: US-S2-F14-006 AC-S2-F14-006-03
  @Transactional(readOnly = true)
  public List<UUID> due() {
    return reads.studentsToEvaluate(locks.now().minus(RECHECK_AFTER), SWEEP);
  }

  /** Evaluates the student's PENDING clearances. */
  // TRACE: US-S2-F14-006 AC-S2-F14-006-02 AC-S2-F14-006-03
  @Transactional
  public void evaluate(UUID student) {
    evaluate(student, null);
  }

  /**
   * Handles the next event of Finance's readiness feed. The effect and the position commit
   * together, so a failure leaves the event to the next call and a repeated read changes nothing.
   * When its student has no clearance, the events after it that have no effect either are passed in
   * the same step.
   *
   * @return whether there was an event
   */
  // TRACE: US-S2-F14-006 AC-S2-F14-006-04 AC-S2-F14-006-07
  @Transactional
  public boolean handleNextChange() {
    List<ReadinessEvent> events = feed.readAfter(checkpoints.position(FEED), 1).events();
    if (events.isEmpty()) {
      return false;
    }
    ReadinessEvent event = events.getFirst();
    long handled = event.position();
    if (!evaluate(event.studentAccountId(), UUID.fromString(event.eventId()))) {
      handled = lastWithoutEffectAfter(handled);
    }
    checkpoints.advance(FEED, handled, locks.now());
    return true;
  }

  /**
   * The position before the next event, of one page, whose student has a clearance. A clearance
   * opened after this read is PENDING and never evaluated, so the sweep picks it up.
   */
  private long lastWithoutEffectAfter(long position) {
    List<ReadinessEvent> events = feed.readAfter(position, PAGE).events();
    Set<UUID> concerned =
        reads.studentsWithClearance(
            events.stream().map(ReadinessEvent::studentAccountId).collect(Collectors.toSet()));
    long last = position;
    for (ReadinessEvent event : events) {
      if (concerned.contains(event.studentAccountId())) {
        break;
      }
      last = event.position();
    }
    return last;
  }

  private record Current(ResidencyStay stay, Clearance clearance) {}

  /**
   * {@code financeEvent} is null when no finance change is being handled. The lock order is the one
   * of C-10 v1 §5 and constitution §V (FC-2, record 31): {@code user_account} and {@code student}
   * at their own tier, the per-student key, the stays, the clearances, Finance's billing guard,
   * then the reference, captured after the guard (R-3), and only then Finance's answer.
   *
   * @return whether the student has a clearance
   */
  private boolean evaluate(UUID student, UUID financeEvent) {
    if (reads.staysWithClearanceOf(student).isEmpty()) {
      return false; // A clearance opened after this read is picked up by the sweep.
    }
    locks.acquireStudent(student);
    List<Current> current = new ArrayList<>();
    // Read again under the student's key: only now is the set of stays stable.
    for (UUID stayId : reads.staysWithClearanceOf(student)) {
      ResidencyStay stay = stays.lockById(stayId).orElseThrow();
      clearances.lockCurrentOf(stayId).ifPresent(c -> current.add(new Current(stay, c)));
    }
    locks.guardBilling(student);
    Instant now = locks.now();
    BalanceReference reference = balances.captureReadReference(now);
    for (Current one : current) {
      if (one.clearance().status() == Clearance.Status.PENDING) {
        finalizeIfReady(one, reference, now);
      } else if (financeEvent != null) {
        review(one, reference, now, financeEvent);
      }
    }
    return true;
  }

  private void finalizeIfReady(Current current, BalanceReference reference, Instant now) {
    Clearance evaluated = current.clearance().evaluated(ask(current.stay(), reference, now));
    clearances.update(evaluated, null, now);
    if (evaluated.status() == Clearance.Status.FINAL) {
      audit.record(AccommodationAudit.clearanceFinalized(evaluated));
    }
  }

  private void review(Current current, BalanceReference reference, Instant now, UUID financeEvent) {
    UUID clearanceId = current.clearance().id();
    if (items.hasOpenOrFrom(clearanceId, financeEvent)) {
      return;
    }
    ClearanceEvaluation result = ask(current.stay(), reference, now);
    if (!result.ready()) {
      ClearanceReviewItem item =
          ClearanceReviewItem.raised(UUID.randomUUID(), clearanceId, financeEvent, result);
      items.create(item);
      audit.record(AccommodationAudit.reviewItemRaised(item));
    }
  }

  /**
   * Finance's answer for the stay as it is now. An answer that names no block but covers another
   * revision of the stay proves nothing about this one, so it counts as incomplete. Finance refuses
   * a stay without any residency (R-2); one that ended the moment it began is not asked about and
   * counts as incomplete, because a refusal would hold up the feed for every other student. Any
   * other refusal counts as incomplete too. {@code from} is the start of the stay's first held bed
   * (its first assignment's {@code effective_start_at}), not the arrival, and {@code
   * stayToExclusive} is the departure (C-10 v1 §2).
   */
  private ClearanceEvaluation ask(ResidencyStay stay, BalanceReference reference, Instant now) {
    String revision = Long.toString(stay.revision());
    Instant from = reads.startOf(stay.id());
    if (!from.isBefore(stay.closedAt())) {
      return incomplete(now, reference);
    }
    FinancialReadiness answer;
    try {
      answer =
          readiness.evaluate(
              stay.studentAccountId(), stay.id(), revision, from, stay.closedAt(), reference);
    } catch (IllegalArgumentException | InvalidDataAccessApiUsageException refused) {
      // Spring wraps a refusal raised in a repository; anything else it wraps is a failure.
      Throwable reason = refused instanceof IllegalArgumentException ? refused : refused.getCause();
      if (!(reason instanceof IllegalArgumentException)) {
        throw refused;
      }
      // Finance refuses before any effect (C-10 v1 §2). Retrying the same event would hold up the
      // feed for every other student, so the answer counts as incomplete, with no finance revision:
      // a
      // PENDING clearance waits for the sweep, and a FINAL one gets a review item.
      LOG.warn("Finance refused a readiness question: {}", reason.getMessage());
      return incomplete(now, reference);
    }
    List<ClearanceBlock> blocks =
        new ArrayList<>(
            answer.blockingCategories().stream()
                .map(block -> ClearanceBlock.valueOf(block.name()))
                .toList());
    if (blocks.isEmpty() && !answer.readyFor(revision)) {
      blocks.add(ClearanceBlock.FINANCE_INCOMPLETE);
    }
    return new ClearanceEvaluation(
        now,
        answer.reference().asOf(),
        answer.reference().ledgerRevision(),
        answer.financeRevision(),
        blocks);
  }

  /** No answer from Finance: nothing is known, so the clearance cannot become FINAL. */
  private static ClearanceEvaluation incomplete(Instant now, BalanceReference reference) {
    return new ClearanceEvaluation(
        now,
        reference.asOf(),
        reference.ledgerRevision(),
        0,
        List.of(ClearanceBlock.FINANCE_INCOMPLETE));
  }
}
