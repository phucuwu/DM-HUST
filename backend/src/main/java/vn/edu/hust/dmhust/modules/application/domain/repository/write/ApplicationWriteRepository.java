package vn.edu.hust.dmhust.modules.application.domain.repository.write;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.application.domain.Appeal;
import vn.edu.hust.dmhust.modules.application.domain.AppealFile;
import vn.edu.hust.dmhust.modules.application.domain.Application;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationOutcome;
import vn.edu.hust.dmhust.modules.application.domain.ReviewDecision;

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

  /**
   * The student's Approved, unallocated applications whose intake is open at {@code at}, read
   * without a lock (005-04).
   */
  List<UUID> approvedInOpenWindow(UUID studentAccountId, Instant at);

  /** Whether the student has a pending appeal in the intake (002-09). */
  boolean pendingAppealExists(UUID intakeId, UUID studentAccountId);

  /** Inserts the application and its revision row. */
  void create(Application application, UUID changedBy);

  /** Updates the application; with {@code newRevisionRow}, also adds a revision row (004-01). */
  void save(Application application, UUID changedBy, boolean newRevisionRow);

  /** Updates the status and revision of rejected applications in one batch (005-08). */
  void saveRejectedBatch(List<Application> applications);

  /**
   * The review deadline of an intake, read without a lock: it cannot change once the intake is
   * published (001-02).
   */
  Optional<Instant> reviewDeadline(UUID intakeId);

  /**
   * The closing instant of an intake's window, read without a lock: it cannot change once the
   * intake is published (001-02).
   */
  Optional<Instant> closesAt(UUID intakeId);

  /**
   * The allocation closing instant of an intake, read without a lock: it cannot change once the
   * intake is published (001-02).
   */
  Optional<Instant> allocationClosesAt(UUID intakeId);

  /** Inserts a review decision (S4). */
  void createReview(ReviewDecision review);

  /** Inserts review decisions in one batch (005-08). */
  void createReviewsBatch(List<ReviewDecision> reviews);

  /** The latest review decision of an application: the one on the highest revision. */
  Optional<ReviewDecision> latestReview(UUID applicationId);

  /** Whether an appeal exists against the rejection {@code reviewId} (008-01). */
  boolean appealExists(UUID reviewId);

  /** {@code SELECT ... FOR UPDATE} of an appeal. */
  Optional<Appeal> findAppealForUpdate(UUID appealId);

  /** The application an appeal belongs to, read without a lock to plan the lock order. */
  Optional<UUID> appealApplication(UUID appealId);

  void createAppeal(Appeal appeal);

  /** The files of a new appeal, stored at its filing instant (008-02). */
  void createAppealFiles(Appeal appeal, List<AppealFile> files);

  /** Stores an appeal's decision. */
  void saveAppeal(Appeal appeal);

  /**
   * Up to {@code limit} Submitted or UnderReview applications of intakes whose review deadline is
   * at or before {@code now}, locked {@code FOR UPDATE SKIP LOCKED} (005-08).
   */
  List<Overdue> overdueForUpdate(Instant now, int limit);

  /**
   * Adds outcomes for 2.08 at the next positions. It locks the position counter until commit, so it
   * is the last write of a decision transaction (S6-H1).
   */
  void createOutcomes(List<ApplicationOutcome> outcomes);

  /** An application past its intake's review deadline. */
  record Overdue(Application application, Instant reviewDeadline) {}

  /** Who owns an application and in which intake it is. */
  record Owner(UUID studentAccountId, UUID intakeId) {}
}
