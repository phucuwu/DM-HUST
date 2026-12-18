package vn.edu.hust.dmhust.modules.application.contract;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Claims a queued application inside 2.05's allocating transaction: contract {@code
 * specs/013-s2-applications/contracts/allocation-queue.md} r2 §3.
 *
 * <p>The claim needs an active transaction and never opens or commits one. It locks the application
 * FOR UPDATE, then reads the injected clock. If the caller's transaction later rolls back, the
 * application is unallocated again with the same revision.
 */
public interface AllocationClaim {

  /**
   * Marks the application allocated and locks it against student edits, inside the caller's
   * transaction. Throws {@code DomainException} and changes nothing when a check fails: {@code
   * APPLICATION_NOT_FOUND}, {@code APPLICATION_REVISION_CHANGED}, {@code APPLICATION_NOT_APPROVED},
   * {@code APPLICATION_ALREADY_ALLOCATED}, {@code ALLOCATION_CLOSED}, {@code ACCOUNT_INACTIVE} or
   * {@code STUDENT_NOT_STUDYING}.
   */
  ClaimedApplication claim(UUID applicationId, long expectedRevision);

  /**
   * The claimed application.
   *
   * @param revision the revision after the claim
   * @param stayStart first day of the stay, inclusive
   * @param stayEnd last day of the stay, inclusive
   */
  record ClaimedApplication(
      UUID applicationId,
      long revision,
      UUID studentAccountId,
      UUID intakeId,
      LocalDate stayStart,
      LocalDate stayEnd,
      Instant claimedAt) {}
}
