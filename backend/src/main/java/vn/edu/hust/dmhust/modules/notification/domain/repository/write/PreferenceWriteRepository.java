package vn.edu.hust.dmhust.modules.notification.domain.repository.write;

import java.time.Instant;
import java.util.UUID;

/** Writes of a student's business-email preference; participates in the caller's transaction. */
public interface PreferenceWriteRepository {

  /**
   * Stores {@code emailsEnabled} for {@code accountId}, creating the row when missing. An existing
   * row gets the value, a new {@code updated_at} and its {@code version} plus one.
   */
  void upsert(UUID accountId, boolean emailsEnabled, Instant now);
}
