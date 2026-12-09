package vn.edu.hust.dmhust.modules.student.application.port.read;

import java.time.Instant;
import java.util.Collection;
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

  /** The profiles of the given accounts; accounts without a profile are absent. */
  List<ProfileRow> findAll(Collection<UUID> accountIds);

  /**
   * Reads the profile and holds a share lock on it until the end of the caller's transaction. The
   * lock changes no state; it makes a concurrent update of the row wait.
   */
  Optional<ProfileRow> findForShare(UUID accountId);

  /**
   * Reads the profiles and holds share locks on them, taken in ascending account id order, until
   * the end of the caller's transaction.
   */
  List<ProfileRow> findAllForShare(Collection<UUID> accountIds);
}
