package vn.edu.hust.dmhust.modules.student.domain.repository.read;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.domain.ProfileRow;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;

/** Persistence operations used by student read use cases. */
public interface StudentProfileReadRepository {

  Optional<ProfileRow> find(UUID accountId);

  Optional<ProfileStatus> statusOf(UUID accountId);

  Optional<Instant> historyLastViewedAt(UUID accountId);

  List<ProfileRow> pending(int page, int size);

  long countPending();
}
