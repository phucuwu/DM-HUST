package vn.edu.hust.dmhust.modules.accommodation.application.residency;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.accommodation.domain.AccommodationError;
import vn.edu.hust.dmhust.modules.accommodation.domain.ReservationInterval;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.housing.contract.AccommodationScope;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock.RoomFacts;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.persistence.lock.TransactionKeyLock;

/**
 * Takes the locks of a residency write in the global order (constitution §V, plan.md "Lock order
 * per command"): the student's rows, the actor's building scope, the rooms' buildings, types and
 * rows in ascending id, and the per-student key. The caller then locks its own rows, takes the
 * billing guard and appends its outcome last.
 */
@Component
public class ResidencyLocks {

  /** The per-student key shared with 2.04 (contract C-14). */
  private static final String STUDENT_KEY = "student-residency";

  private final StudentEligibility eligibility;
  private final AccommodationScope scopes;
  private final RoomCapacityLock rooms;
  private final TransactionKeyLock keyLock;
  private final FinanceBillingGuard billing;
  private final Clock clock;

  public ResidencyLocks(
      StudentEligibility eligibility,
      AccommodationScope scopes,
      RoomCapacityLock rooms,
      TransactionKeyLock keyLock,
      FinanceBillingGuard billing,
      Clock clock) {
    this.eligibility = eligibility;
    this.scopes = scopes;
    this.rooms = rooms;
    this.keyLock = keyLock;
    this.billing = billing;
    this.clock = clock;
  }

  /** The locked rooms, and the recording instant read after every lock wait. */
  public record Locked(Map<UUID, RoomFacts> rooms, Instant now) {
    public Locked {
      rooms = Map.copyOf(rooms);
    }

    /** The stated effective instant, or the recording instant when none is stated (P-02). */
    public Instant effective(Instant stated) {
      Instant at = stated == null ? now : stated.truncatedTo(ChronoUnit.MICROS);
      if (at.isAfter(now)) {
        throw AccommodationError.EFFECTIVE_TIME_IN_FUTURE.exception();
      }
      return at;
    }
  }

  /**
   * Locks everything up to the per-student key. {@code reach} is the period the command may change;
   * the rooms' types are locked over it and today. A room outside the actor's scope is NOT_FOUND,
   * as a missing one is (AC-S2-F14-003-04).
   */
  // TRACE: US-S2-F14-003 AC-S2-F14-003-04 AC-S2-F14-003-05 BR-RM-01 BR-AUTH-04
  // TRACE: US-S2-F14-009 AC-S2-F14-009-02 BR-AUTH-04
  public Locked acquire(UUID staff, UUID student, Set<UUID> roomIds, ReservationInterval reach) {
    // The account and profile rows come first: the billing guard's row references the student.
    eligibility.readLocked(student);
    AccommodationScope.Scope scope = scopes.lockedOf(staff);
    Instant started = now();
    Instant tomorrow = started.plus(1, ChronoUnit.DAYS);
    Instant from = reach.from().isBefore(started) ? reach.from() : started;
    Instant until =
        reach.until() == null || reach.until().isBefore(tomorrow) ? tomorrow : reach.until();
    Map<UUID, RoomFacts> facts = rooms.lock(roomIds, from, until).rooms();
    boolean allowed =
        facts.size() == roomIds.size()
            && facts.values().stream().allMatch(room -> scope.includes(room.buildingId()));
    if (!allowed) {
      throw DomainException.notFound();
    }
    keyLock.lock(STUDENT_KEY, student);
    return new Locked(facts, now());
  }

  /** The locks of a command that changes no room: the actor's scope and the per-student key. */
  public Locked acquire(UUID staff, UUID student, UUID buildingId) {
    if (!scopes.lockedOf(staff).includes(buildingId)) {
      throw DomainException.notFound();
    }
    keyLock.lock(STUDENT_KEY, student);
    return new Locked(Map.of(), now());
  }

  /** The locks of a change without an actor: the student's rows, then the per-student key. */
  // TRACE: US-S2-F14-006 AC-S2-F14-006-03
  public void acquireStudent(UUID student) {
    eligibility.readLocked(student);
    keyLock.lock(STUDENT_KEY, student);
  }

  /**
   * C's billing guard, after this module's own rows and before the change ([DEC5] C-1): a charge
   * being issued for the student sees all of the change or none of it.
   */
  // TRACE: US-S2-F14-006 AC-S2-F14-006-06
  public void guardBilling(UUID student) {
    billing.lock(Set.of(student));
  }

  /** The recording instant at the database's precision (http-api.md §2, "Time"). */
  public Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }
}
