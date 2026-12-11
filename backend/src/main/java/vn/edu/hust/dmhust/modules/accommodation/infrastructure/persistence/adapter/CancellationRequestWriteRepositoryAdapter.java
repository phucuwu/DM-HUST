package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.adapter;

import jakarta.persistence.EntityManager;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.accommodation.domain.AccommodationError;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequest;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.CancellationRequestWriteRepository;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.CancellationRequestEntity;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.jpa.CancellationRequestJpaRepository;

@Repository
public class CancellationRequestWriteRepositoryAdapter
    implements CancellationRequestWriteRepository {

  static final String PENDING_INDEX = "ux_cancellation_request_pending";

  private final CancellationRequestJpaRepository jpa;
  private final EntityManager entityManager;

  public CancellationRequestWriteRepositoryAdapter(
      CancellationRequestJpaRepository jpa, EntityManager entityManager) {
    this.jpa = jpa;
    this.entityManager = entityManager;
  }

  /**
   * Inserts and flushes, so a violation surfaces inside the command. A second PENDING request for
   * the assignment, which the handler's check under the per-student key should already have
   * refused, is answered as {@link AccommodationError#CANCELLATION_REQUEST_PENDING} (second guard).
   */
  @Override
  public void insert(CancellationRequest request) {
    try {
      entityManager.persist(CancellationRequestEntity.created(request));
      entityManager.flush();
    } catch (DataIntegrityViolationException | jakarta.persistence.PersistenceException failure) {
      if (violates(failure, PENDING_INDEX)) {
        throw AccommodationError.CANCELLATION_REQUEST_PENDING.exception();
      }
      throw failure;
    }
  }

  private static boolean violates(Throwable failure, String constraint) {
    for (Throwable t = failure; t != null; t = t.getCause()) {
      if (t instanceof ConstraintViolationException violation
          && constraint.equals(violation.getConstraintName())) {
        return true;
      }
    }
    return false;
  }

  @Override
  public Optional<CancellationRequest> lockById(UUID id) {
    return jpa.findForUpdate(id).map(CancellationRequestEntity::toDomain);
  }

  @Override
  public void update(CancellationRequest request) {
    CancellationRequestEntity entity =
        jpa.findById(request.id()).orElseThrow(() -> new IllegalStateException("request vanished"));
    entity.apply(request);
  }
}
