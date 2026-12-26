package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.adapter;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyEvent;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.ResidencyEventWriteRepository;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.ResidencyEventEntity;

@Repository
public class ResidencyEventWriteRepositoryAdapter implements ResidencyEventWriteRepository {

  private final EntityManager entityManager;

  public ResidencyEventWriteRepositoryAdapter(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  public void append(ResidencyEvent event) {
    entityManager.persist(new ResidencyEventEntity(event));
    entityManager.flush();
  }
}
