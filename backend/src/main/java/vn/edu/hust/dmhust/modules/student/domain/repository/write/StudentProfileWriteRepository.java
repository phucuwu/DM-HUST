package vn.edu.hust.dmhust.modules.student.domain.repository.write;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.domain.ProfileInput;
import vn.edu.hust.dmhust.modules.student.domain.ProfileRow;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;

/** Persistence operations used by student write use cases. */
public interface StudentProfileWriteRepository {

  Optional<ProfileRow> lock(UUID accountId);

  /**
   * Inserts a new PENDING profile row.
   *
   * @throws ProfileAlreadyExistsException if a profile row already exists for {@code accountId}
   * @throws vn.edu.hust.dmhust.platform.error.DomainException if {@code in.studentId()} is already
   *     reserved by another PENDING or APPROVED profile
   */
  void insertPending(UUID accountId, ProfileInput in, String fullNameSearch, Instant now);

  /**
   * Replaces a PENDING or REJECTED profile row and sets it back to PENDING.
   *
   * @throws vn.edu.hust.dmhust.platform.error.DomainException if {@code in.studentId()} is already
   *     reserved by another PENDING or APPROVED profile
   */
  void resubmit(UUID accountId, ProfileInput in, String fullNameSearch, Instant now);

  void updatePhone(UUID accountId, String phone, Instant now);

  Optional<ProfileRow> lockShared(UUID accountId);

  void correct(UUID accountId, Map<String, String> fields, UUID admin, Instant now);

  void markHistoryViewed(UUID accountId, Instant now);

  void review(
      UUID accountId,
      ProfileStatus decision,
      UUID reviewer,
      String reviewerRole,
      String reason,
      Instant now);
}
