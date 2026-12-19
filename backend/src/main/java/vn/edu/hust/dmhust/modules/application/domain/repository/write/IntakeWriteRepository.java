package vn.edu.hust.dmhust.modules.application.domain.repository.write;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.application.domain.Intake;
import vn.edu.hust.dmhust.modules.application.domain.Versioned;

public interface IntakeWriteRepository {

  /** {@code SELECT ... FOR UPDATE}: edit, publish and cancel. */
  Optional<Versioned<Intake>> findForUpdate(UUID id);

  /**
   * {@code SELECT ... FOR SHARE}: student submissions and edits read the intake under a share lock,
   * after the eligibility locks and before the application (plan.md, transactions and locks).
   */
  Optional<Intake> findForShare(UUID id);

  /**
   * Serializes publications for the rest of the transaction, so two intakes whose periods overlap
   * are never both published (001-06, data-model.md: advisory lock on the intake table).
   */
  void lockPublications();

  /**
   * Whether another published, not cancelled intake's allocation closes at or after {@code opensAt}
   * (001-06).
   */
  boolean publishedOverlaps(UUID exceptId, Instant opensAt);

  long create(Intake intake, UUID actor, Instant now);

  long update(Intake intake);
}
