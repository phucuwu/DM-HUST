package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.adapter;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.accommodation.domain.Clearance;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.ClearanceWriteRepository;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.ClearanceEntity;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.jpa.ClearanceJpaRepository;

@Repository
public class ClearanceWriteRepositoryAdapter implements ClearanceWriteRepository {

  private final ClearanceJpaRepository jpa;

  public ClearanceWriteRepositoryAdapter(ClearanceJpaRepository jpa) {
    this.jpa = jpa;
  }

  @Override
  public void create(Clearance clearance, UUID actor, Instant now) {
    jpa.saveAndFlush(ClearanceEntity.created(clearance, actor, now));
  }

  @Override
  public Optional<Clearance> lockById(UUID id) {
    return jpa.findForUpdate(id).map(ClearanceEntity::toDomain);
  }

  // TRACE: US-S2-F14-007 AC-S2-F14-007-04
  @Override
  public Optional<Clearance> lockCurrentOf(UUID stayId) {
    return jpa.findCurrentForUpdate(stayId).map(ClearanceEntity::toDomain);
  }

  @Override
  public void update(Clearance clearance, UUID actor, Instant now) {
    ClearanceEntity entity =
        jpa.findById(clearance.id())
            .orElseThrow(() -> new IllegalStateException("clearance vanished"));
    entity.apply(clearance, actor, now);
    jpa.saveAndFlush(entity);
  }
}
