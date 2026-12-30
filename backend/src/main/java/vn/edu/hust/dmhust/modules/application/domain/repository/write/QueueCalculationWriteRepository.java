package vn.edu.hust.dmhust.modules.application.domain.repository.write;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.application.domain.QueueCalculation;

/** The retained queue calculations (006-02, 006-05). Rows are only ever added. */
public interface QueueCalculationWriteRepository {

  /**
   * Up to {@code limit} published intakes with no first ranking yet, whose window has closed, whose
   * allocation is still open, and that have no application waiting for review or have reached their
   * review deadline.
   */
  List<UUID> dueForInitialRanking(Instant now, int limit);

  /** The ranking policy of an intake; it cannot change once the intake is published (001-02). */
  Optional<String> policy(UUID intakeId);

  /**
   * Adds a calculation.
   *
   * @return false when it is a first ranking and the intake already has one; nothing is added then
   */
  boolean create(QueueCalculation calculation);
}
