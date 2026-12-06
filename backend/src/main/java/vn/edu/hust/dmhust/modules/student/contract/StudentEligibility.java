package vn.edu.hust.dmhust.modules.student.contract;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Student eligibility facts for other modules: contract C-01 of S2-F12 ({@code
 * specs/012-s2-account-administration/contracts/student-eligibility.md}), used by 2.04 applications
 * and 2.05 allocation (AC-S2-F12-009-02, 009-03).
 *
 * <p>An unknown id or a Staff account answers {@code NOT_A_STUDENT} with every other fact false or
 * empty, so the answer never says which. There is no caching: every call reads committed data. A
 * {@code null} id, collection or element throws {@link NullPointerException}; a database error or
 * lock timeout propagates and rolls the caller's transaction back.
 */
public interface StudentEligibility {

  /**
   * Snapshot read; joins the caller's transaction when there is one, or opens a read-only one.
   * Takes no lock: for lists and displays, never for a decision that must hold at commit.
   */
  Facts read(UUID accountId);

  /**
   * Snapshot read of several accounts; one entry per distinct requested id, unknown ids included.
   * Takes no lock, and never replaces the locked read.
   *
   * @throws IllegalArgumentException above 1000 distinct ids
   */
  Map<UUID, Facts> readAll(Collection<UUID> accountIds);

  /**
   * Locked read inside the caller's transaction (MANDATORY propagation: outside one it throws
   * {@code IllegalTransactionStateException}). Takes {@code user_account FOR SHARE}, then {@code
   * student FOR SHARE}, and holds both until the caller's transaction ends, so a concurrent
   * deactivation or enrollment change waits, or is waited for. Call it before taking any lock of a
   * later tier, in the same transaction as the write that depends on it.
   */
  Facts readLocked(UUID accountId);

  /**
   * Locked read of several accounts inside the caller's transaction (MANDATORY propagation). Takes
   * every {@code user_account} row FOR SHARE in ascending id order, then every {@code student} row
   * FOR SHARE in ascending id order, and holds them until the caller's transaction ends. One entry
   * per distinct requested id, unknown ids included. Call it once, with every id the transaction
   * needs, before taking any lock of a later tier; never call {@link #readLocked} in a loop.
   *
   * @throws IllegalArgumentException above 1000 distinct ids, before any lock
   */
  Map<UUID, Facts> readAllLocked(Collection<UUID> accountIds);

  /**
   * The facts of one account.
   *
   * @param subject {@code STUDENT} when the account exists and is classified Student
   * @param accountActive the account is Active; always {@code false} for {@code NOT_A_STUDENT}
   * @param profileApproved a profile exists with status APPROVED
   * @param enrollment the profile's enrollment status; empty without a profile or when blank
   */
  record Facts(
      UUID accountId,
      Subject subject,
      boolean accountActive,
      boolean profileApproved,
      Optional<Enrollment> enrollment) {

    /** Active Student account, approved profile and enrollment STUDYING ([APP] §2.2). */
    public boolean eligibleForAccommodation() {
      return subject == Subject.STUDENT
          && accountActive
          && profileApproved
          && enrollment.filter(e -> e == Enrollment.STUDYING).isPresent();
    }
  }

  /** Whether the id is a Student account; unknown ids and Staff accounts are not. */
  enum Subject {
    STUDENT,
    NOT_A_STUDENT
  }

  /** Enrollment status. Consumers treat a value they do not know as not STUDYING. */
  enum Enrollment {
    STUDYING,
    ON_LEAVE,
    GRADUATED,
    WITHDRAWN
  }
}
