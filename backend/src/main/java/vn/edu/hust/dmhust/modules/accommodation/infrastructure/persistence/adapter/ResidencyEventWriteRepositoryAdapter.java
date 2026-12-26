package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.adapter;

import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyEvent;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.ResidencyEventWriteRepository;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.ResidencyEventEntity;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.jpa.ResidencyEventJpaRepository;

@Repository
public class ResidencyEventWriteRepositoryAdapter implements ResidencyEventWriteRepository {

  private final ResidencyEventJpaRepository jpa;

  public ResidencyEventWriteRepositoryAdapter(ResidencyEventJpaRepository jpa) {
    this.jpa = jpa;
  }

  @Override
  public void create(ResidencyEvent event) {
    jpa.saveAndFlush(new ResidencyEventEntity(event));
  }
}
