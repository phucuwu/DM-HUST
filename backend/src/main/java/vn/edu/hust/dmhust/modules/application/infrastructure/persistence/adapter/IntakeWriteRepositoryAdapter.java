package vn.edu.hust.dmhust.modules.application.infrastructure.persistence.adapter;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.application.domain.Intake;
import vn.edu.hust.dmhust.modules.application.domain.Versioned;
import vn.edu.hust.dmhust.modules.application.domain.repository.write.IntakeWriteRepository;
import vn.edu.hust.dmhust.modules.application.infrastructure.persistence.entity.IntakeEntity;
import vn.edu.hust.dmhust.modules.application.infrastructure.persistence.jpa.IntakeJpaRepository;

@Repository
public class IntakeWriteRepositoryAdapter implements IntakeWriteRepository {

  /** Fixed key of the publication lock: the first 8 bytes of "application.intake-publish". */
  static final long PUBLICATION_LOCK = 0x6170706c2e696e74L;

  private final IntakeJpaRepository repository;

  @PersistenceContext private EntityManager entityManager;

  public IntakeWriteRepositoryAdapter(IntakeJpaRepository repository) {
    this.repository = repository;
  }

  @Override
  public Optional<Versioned<Intake>> findForUpdate(UUID id) {
    return repository
        .findForUpdate(id)
        .map(entity -> new Versioned<>(entity.toDomain(), entity.getVersion()));
  }

  @Override
  public Optional<Intake> findForShare(UUID id) {
    return repository.findForShare(id).map(IntakeEntity::toDomain);
  }

  // TRACE: US-S2-F13-001 AC-S2-F13-001-06
  @Override
  public void lockPublications() {
    entityManager
        .createNativeQuery("SELECT 1 FROM pg_advisory_xact_lock(:key)")
        .setParameter("key", PUBLICATION_LOCK)
        .getSingleResult();
  }

  // TRACE: US-S2-F13-001 AC-S2-F13-001-06
  @Override
  public boolean publishedOverlaps(UUID exceptId, Instant opensAt) {
    Object found =
        entityManager
            .createNativeQuery(
                "SELECT EXISTS (SELECT 1 FROM intake WHERE id <> :except"
                    + " AND published_at IS NOT NULL AND cancelled_at IS NULL"
                    + " AND allocation_closes_at >= :opens)")
            .setParameter("except", exceptId)
            .setParameter("opens", opensAt)
            .getSingleResult();
    return Boolean.TRUE.equals(found);
  }

  @Override
  public long create(Intake intake, UUID actor, Instant now) {
    IntakeEntity entity = IntakeEntity.created(intake, actor, now);
    entityManager.persist(entity);
    entityManager.flush();
    return entity.getVersion();
  }

  @Override
  public long update(Intake intake) {
    IntakeEntity entity = entityManager.find(IntakeEntity.class, intake.id());
    if (entity == null) {
      throw new IllegalStateException("Intake not loaded in persistence context: " + intake.id());
    }
    entity.apply(intake);
    entityManager.flush();
    return entity.getVersion();
  }
}
