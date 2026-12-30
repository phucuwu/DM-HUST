package vn.edu.hust.dmhust.modules.accommodation.support;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import vn.edu.hust.dmhust.modules.application.contract.AllocationClaim;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue.RankedCandidate;

/**
 * Base of the cross-owner tests of contract r2 §7: 2.05's commands on 2.04's real {@link
 * AllocationQueue} and {@link AllocationClaim}, which take the place of {@link
 * ApplicationQueueDouble} in this context.
 */
@Import(RealQueueIT.RealProducers.class)
public abstract class RealQueueIT extends ResidencyIT {

  private static final String QUEUE = "readAllocationQueueHandler";
  private static final String CLAIM = "manageAllocationClaimHandler";

  @Autowired
  @Qualifier(QUEUE)
  private AllocationQueue realQueue;

  /** Makes 2.04's own beans the ones that 2.05 is given. */
  @TestConfiguration(proxyBeanMethods = false)
  static class RealProducers {
    @Bean
    static BeanFactoryPostProcessor realQueueAndClaim() {
      return beans -> {
        beans.getBeanDefinition("applicationQueueDouble").setPrimary(false);
        beans.getBeanDefinition(QUEUE).setPrimary(true);
        beans.getBeanDefinition(CLAIM).setPrimary(true);
      };
    }
  }

  /** The queue is one list for every intake, so what other tests left in it is taken out. */
  @BeforeEach
  protected void emptyRealQueue() {
    jdbc.update(
        "UPDATE accommodation_application SET allocated_at = submitted_at"
            + " WHERE status = 'APPROVED' AND allocated_at IS NULL");
  }

  /** An approved application with {@code hardship} points in an intake that has been ranked. */
  protected Applied ranked(UUID student, int hardship, LocalDate start, LocalDate end) {
    Applied application = apply(student, hardship, start, end);
    jdbc.update(
        "UPDATE intake SET closes_at = ?, review_deadline = ? WHERE id ="
            + " (SELECT intake_id FROM accommodation_application WHERE id = ?)",
        Timestamp.from(NOW.minus(Duration.ofDays(8))),
        Timestamp.from(NOW.minus(Duration.ofDays(1))),
        application.id());
    jdbc.update(
        "INSERT INTO application_review (id, application_id, application_revision, decision,"
            + " disability_point, hardship_point, decided_by, decided_at)"
            + " VALUES (?, ?, ?, 'APPROVED', 0, ?, ?, ?)",
        UUID.randomUUID(),
        application.id(),
        application.revision() - 1,
        hardship,
        staff,
        Timestamp.from(NOW.minus(Duration.ofDays(2))));
    return application;
  }

  protected Applied ranked(int hardship) {
    return ranked(studying(), hardship, FEB_1, JUN_30);
  }

  /** The given applications that are in the real queue now, in its order. */
  protected List<UUID> queued(Applied... applications) {
    Set<UUID> ids = Set.of(List.of(applications).stream().map(Applied::id).toArray(UUID[]::new));
    return realQueue.rankedCandidates(clock.instant()).stream()
        .map(RankedCandidate::applicationId)
        .filter(ids::contains)
        .toList();
  }
}
