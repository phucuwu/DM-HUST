package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.adapter;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.accommodation.domain.ClearanceReviewItem;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.ClearanceReviewItemWriteRepository;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.ClearanceReviewItemEntity;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.jpa.ClearanceReviewItemJpaRepository;

@Repository
public class ClearanceReviewItemWriteRepositoryAdapter
    implements ClearanceReviewItemWriteRepository {

  private final ClearanceReviewItemJpaRepository jpa;

  public ClearanceReviewItemWriteRepositoryAdapter(ClearanceReviewItemJpaRepository jpa) {
    this.jpa = jpa;
  }

  @Override
  public void create(ClearanceReviewItem item) {
    jpa.saveAndFlush(ClearanceReviewItemEntity.created(item));
  }

  @Override
  public Optional<ClearanceReviewItem> lockById(UUID id) {
    return jpa.findForUpdate(id).map(ClearanceReviewItemEntity::toDomain);
  }

  // TRACE: US-S2-F14-006 AC-S2-F14-006-07
  @Override
  public boolean hasOpenOrFrom(UUID clearanceId, UUID financeEventId) {
    return jpa.existsOpenOrFrom(clearanceId, financeEventId);
  }

  @Override
  public void update(ClearanceReviewItem item) {
    ClearanceReviewItemEntity entity =
        jpa.findById(item.id())
            .orElseThrow(() -> new IllegalStateException("review item vanished"));
    entity.apply(item);
    jpa.saveAndFlush(entity);
  }
}
