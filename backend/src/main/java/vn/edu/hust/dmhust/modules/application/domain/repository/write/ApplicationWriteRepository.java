package vn.edu.hust.dmhust.modules.application.domain.repository.write;

import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.application.domain.Application;

/** Application writes. Every check query runs after the caller holds its locks. */
public interface ApplicationWriteRepository {

  /** The next reference, {@code APP-{year}-{000000}}, from {@code application_reference_seq}. */
  String nextReference(int year);

  /** {@code SELECT ... FOR UPDATE}. */
  Optional<Application> findForUpdate(UUID id);

  /** The owner and intake of an application, read without a lock to plan the lock order. */
  Optional<Owner> owner(UUID id);

  /**
   * Whether the student has a Submitted, UnderReview or unallocated Approved application in the
   * intake other than {@code exceptId} (002-05).
   */
  boolean activeExists(UUID intakeId, UUID studentAccountId, UUID exceptId);

  /** Whether the student has a pending appeal in the intake (002-09). */
  boolean pendingAppealExists(UUID intakeId, UUID studentAccountId);

  /** Inserts the application and its revision row. */
  void create(Application application, UUID changedBy);

  /** Updates the application; with {@code newRevisionRow}, also adds a revision row (004-01). */
  void save(Application application, UUID changedBy, boolean newRevisionRow);

  /** Who owns an application and in which intake it is. */
  record Owner(UUID studentAccountId, UUID intakeId) {}
}
