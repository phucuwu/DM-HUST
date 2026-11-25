package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.housing.domain.Building;
import vn.edu.hust.dmhust.modules.housing.domain.Versioned;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.BuildingWriteRepository;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity.BuildingEntity;

@Repository
public class BuildingWriteAdapter implements BuildingWriteRepository {

  private final BuildingRepository repository;

  public BuildingWriteAdapter(BuildingRepository repository) {
    this.repository = repository;
  }

  @Override
  public Optional<Versioned<Building>> findForUpdate(UUID id) {
    return repository
        .findForUpdate(id)
        .map(entity -> new Versioned<>(entity.toDomain(), entity.getVersion()));
  }

  @Override
  public Optional<Building> findForShare(UUID id) {
    return repository.findForShare(id).map(BuildingEntity::toDomain);
  }
}
