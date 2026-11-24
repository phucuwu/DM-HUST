package vn.edu.hust.dmhust.modules.student.domain.repository.write;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.domain.ProfileInput;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;
import vn.edu.hust.dmhust.modules.student.domain.repository.read.ProfileRow;

/** Persistence operations used by student write use cases. */
public interface StudentProfileWriteRepository {
  public static final String STUDENT_ID_INDEX = "ux_student_student_id_reserved";
  public static final String PRIMARY_KEY = "pk_student";

  Optional<ProfileRow> lock(UUID accountId);

  void insertPending(UUID accountId, ProfileInput in, String fullNameSearch, Instant now);

  void resubmit(UUID accountId, ProfileInput in, String fullNameSearch, Instant now);

  void updatePhone(UUID accountId, String phone, Instant now);

  Optional<ProfileRow> lockShared(UUID accountId);

  void correct(UUID accountId, Map<String, String> fields, UUID admin, Instant now);

  void markHistoryViewed(UUID accountId, Instant now);

  void review(UUID accountId, ProfileStatus decision, UUID reviewer, String reason, Instant now);

  Optional<ProfileRow> find(UUID accountId);
}
