package vn.edu.hust.dmhust.modules.student.contract;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Minimal student labels for authorized consumers: contract C-04 of S2-F12 (AC-S2-F12-009-04),
 * agreed by D for staff views and by C for billing subjects, for labels only.
 *
 * <p>A label carries the Student ID and full name, never email, study, financial or evidence data.
 * It is {@link Label.Known} only for a Student account whose profile is PENDING or APPROVED: only
 * those states keep the Student ID unique, and a REJECTED profile may carry someone else's ID.
 * Every other id, including a Student without a profile, a Staff account and an unknown id, is
 * {@link Label.Unknown}, so the answer never says which. The account's Active state does not
 * matter.
 */
public interface StudentLabels {

  /**
   * One label per distinct requested id. Joins the caller's transaction, or opens a read-only one;
   * reads committed data and takes no lock.
   *
   * @throws IllegalArgumentException above 1000 distinct ids, before any query
   * @throws NullPointerException for a {@code null} collection or element
   */
  Map<UUID, Label> of(Collection<UUID> accountIds);

  /** The label of one account. */
  sealed interface Label permits Label.Known, Label.Unknown {

    UUID accountId();

    /** A student with a PENDING or APPROVED profile. */
    record Known(UUID accountId, String studentId, String fullName) implements Label {}

    /** Any other id. */
    record Unknown(UUID accountId) implements Label {}
  }
}
