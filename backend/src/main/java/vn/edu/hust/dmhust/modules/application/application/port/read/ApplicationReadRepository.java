package vn.edu.hust.dmhust.modules.application.application.port.read;

import java.util.Optional;
import java.util.UUID;

/** Student reads of their own applications; the owner filter is part of every query (003-02). */
public interface ApplicationReadRepository {

  /** Newest submission first, then reference. */
  ReadSlice<OwnApplicationRow> ownApplications(UUID studentAccountId, long offset, int size);

  Optional<OwnApplicationRow> ownApplication(UUID studentAccountId, UUID applicationId);
}
