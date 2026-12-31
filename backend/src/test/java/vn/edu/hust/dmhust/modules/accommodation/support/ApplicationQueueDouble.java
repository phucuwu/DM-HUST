package vn.edu.hust.dmhust.modules.accommodation.support;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.RandomAccess;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.application.contract.AllocationClaim;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility.Enrollment;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * Test-scope double of 2.04's queue and claim (contract r2 §2, §3), used until their
 * implementations are on {@code main} (S2-F14 research R-16); it is no evidence of the real
 * cross-owner behavior. It works on the real {@code accommodation_application} rows inside the
 * caller's transaction, so a rollback restores an application as the contract says. Only
 * applications enrolled by the current test are in its queue.
 */
public final class ApplicationQueueDouble implements AllocationQueue, AllocationClaim {

  private final JdbcTemplate jdbc;
  private final Clock clock;
  private final StudentEligibility eligibility;
  private final Map<UUID, Integer> scores = new ConcurrentHashMap<>();
  private final AtomicReference<RuntimeException> outage = new AtomicReference<>();
  private final AtomicReference<Runnable> afterRead = new AtomicReference<>();
  private volatile int usable = Integer.MAX_VALUE;

  ApplicationQueueDouble(JdbcTemplate jdbc, Clock clock, StudentEligibility eligibility) {
    this.jdbc = jdbc;
    this.clock = clock;
    this.eligibility = eligibility;
  }

  /** Empties the queue and ends an outage. */
  public void reset() {
    scores.clear();
    outage.set(null);
    afterRead.set(null);
    usable = Integer.MAX_VALUE;
  }

  void enroll(UUID applicationId, int score) {
    scores.put(applicationId, score);
  }

  /** Every later queue read fails with {@code failure}. */
  public void failWith(RuntimeException failure) {
    outage.set(failure);
  }

  /** Runs {@code change} once, between the next queue read and what its caller reads next. */
  public void afterNextRead(Runnable change) {
    afterRead.set(change);
  }

  /** In every later queue, using a candidate after the first {@code count} finds no database. */
  public void failAfter(int count) {
    usable = count;
  }

  private record Row(
      UUID id,
      long revision,
      String reference,
      UUID student,
      UUID intake,
      LocalDate start,
      LocalDate end,
      String preferences,
      Instant applicationTime,
      Instant closesAt,
      String status,
      boolean allocated) {}

  private Optional<Row> row(UUID id) {
    return jdbc
        .query(
            "SELECT a.*, i.allocation_closes_at FROM accommodation_application a"
                + " JOIN intake i ON i.id = a.intake_id WHERE a.id = ?",
            (r, n) ->
                new Row(
                    r.getObject("id", UUID.class),
                    r.getLong("revision"),
                    r.getString("reference"),
                    r.getObject("student_account_id", UUID.class),
                    r.getObject("intake_id", UUID.class),
                    r.getObject("stay_start", LocalDate.class),
                    r.getObject("stay_end", LocalDate.class),
                    r.getString("preferences"),
                    r.getTimestamp("application_time").toInstant(),
                    r.getTimestamp("allocation_closes_at").toInstant(),
                    r.getString("status"),
                    r.getTimestamp("allocated_at") != null),
            id)
        .stream()
        .findFirst();
  }

  @Override
  public List<RankedCandidate> rankedCandidates(Instant at) {
    RuntimeException failure = outage.get();
    if (failure != null) {
      throw failure;
    }
    List<Row> rows =
        scores.keySet().stream()
            .flatMap(id -> row(id).stream())
            .filter(r -> r.status().equals("APPROVED") && !r.allocated())
            .filter(r -> r.closesAt().isAfter(at))
            .sorted(
                Comparator.comparing((Row r) -> -scores.get(r.id()))
                    .thenComparing(Row::applicationTime)
                    .thenComparing(Row::reference))
            .toList();
    List<RankedCandidate> queue = new ArrayList<>();
    for (Row r : rows) {
      queue.add(
          new RankedCandidate(
              r.id(),
              r.revision(),
              r.reference(),
              r.student(),
              r.intake(),
              r.start(),
              r.end(),
              r.preferences(),
              scores.get(r.id()),
              r.applicationTime(),
              queue.size() + 1,
              r.closesAt(),
              Optional.empty()));
    }
    Runnable change = afterRead.getAndSet(null);
    if (change != null) {
      change.run();
    }
    return new Queue(queue, usable);
  }

  /** Like the real queue, it can fail when a candidate is used rather than when it is read. */
  private static final class Queue extends AbstractList<RankedCandidate> implements RandomAccess {
    private final List<RankedCandidate> candidates;
    private final int usable;

    private Queue(List<RankedCandidate> candidates, int usable) {
      this.candidates = candidates;
      this.usable = usable;
    }

    @Override
    public RankedCandidate get(int index) {
      if (index >= usable) {
        throw new DataAccessResourceFailureException("no connection");
      }
      return candidates.get(index);
    }

    @Override
    public int size() {
      return candidates.size();
    }
  }

  @Override
  public ClaimedApplication claim(UUID applicationId, long expectedRevision) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()) {
      throw new IllegalStateException("A claim needs the caller's transaction");
    }
    if (jdbc.queryForList(
            "SELECT id FROM accommodation_application WHERE id = ? FOR UPDATE",
            UUID.class,
            applicationId)
        .isEmpty()) {
      throw DomainException.notFound("APPLICATION_NOT_FOUND", "x");
    }
    Instant now = clock.instant();
    Row row = row(applicationId).orElseThrow();
    refuseWhen(row.revision() != expectedRevision, "APPLICATION_REVISION_CHANGED");
    refuseWhen(!row.status().equals("APPROVED"), "APPLICATION_NOT_APPROVED");
    refuseWhen(row.allocated(), "APPLICATION_ALREADY_ALLOCATED");
    refuseWhen(!now.isBefore(row.closesAt()), "ALLOCATION_CLOSED");
    StudentEligibility.Facts facts = eligibility.read(row.student());
    refuseWhen(!facts.accountActive(), "ACCOUNT_INACTIVE");
    refuseWhen(
        facts.enrollment().filter(e -> e == Enrollment.STUDYING).isEmpty(), "STUDENT_NOT_STUDYING");
    jdbc.update(
        "UPDATE accommodation_application SET allocated_at = ?, revision = revision + 1"
            + " WHERE id = ?",
        Timestamp.from(now),
        applicationId);
    return new ClaimedApplication(
        applicationId,
        row.revision() + 1,
        row.student(),
        row.intake(),
        row.start(),
        row.end(),
        now);
  }

  private static void refuseWhen(boolean refused, String code) {
    if (refused) {
      throw DomainException.conflict(code, "x");
    }
  }

  /** The double in place of 2.04's beans. */
  @TestConfiguration(proxyBeanMethods = false)
  public static class Config {
    @Bean
    @Primary
    ApplicationQueueDouble applicationQueueDouble(
        JdbcTemplate jdbc, Clock clock, StudentEligibility eligibility) {
      return new ApplicationQueueDouble(jdbc, clock, eligibility);
    }
  }
}
