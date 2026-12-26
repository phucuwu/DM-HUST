package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.adapter;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyStay;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.ResidencyStayWriteRepository;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.ResidencyStayEntity;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.jpa.ResidencyStayJpaRepository;

@Repository
public class ResidencyStayWriteRepositoryAdapter implements ResidencyStayWriteRepository {

  private final ResidencyStayJpaRepository jpa;

  public ResidencyStayWriteRepositoryAdapter(ResidencyStayJpaRepository jpa) {
    this.jpa = jpa;
  }

  @Override
  public void create(ResidencyStay stay, UUID actor, Instant now) {
    jpa.saveAndFlush(ResidencyStayEntity.created(stay, actor, now));
  }

  @Override
  public Optional<ResidencyStay> lockById(UUID id) {
    return jpa.findForUpdate(id).map(ResidencyStayEntity::toDomain);
  }

  @Override
  public void update(ResidencyStay stay, UUID actor, Instant now) {
    ResidencyStayEntity entity =
        jpa.findById(stay.id()).orElseThrow(() -> new IllegalStateException("stay vanished"));
    entity.apply(stay, actor, now);
    jpa.saveAndFlush(entity);
  }
}
