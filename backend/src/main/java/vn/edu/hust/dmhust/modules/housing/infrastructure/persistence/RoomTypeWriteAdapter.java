package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.housing.domain.CapacityVersion;
import vn.edu.hust.dmhust.modules.housing.domain.RoomType;
import vn.edu.hust.dmhust.modules.housing.domain.Versioned;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.RoomTypeWriteRepository;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity.CapacityVersionEntity;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity.RoomTypeEntity;

@Repository
public class RoomTypeWriteAdapter implements RoomTypeWriteRepository {

  private final RoomTypeRepository repository;

  public RoomTypeWriteAdapter(RoomTypeRepository repository) {
    this.repository = repository;
  }

  @Override
  public Optional<Versioned<RoomType>> findForUpdate(UUID id) {
    return repository
        .findForUpdate(id)
        .map(entity -> new Versioned<>(entity.toDomain(), entity.getVersion()));
  }

  @Override
  public Optional<RoomType> findForShare(UUID id) {
    return repository.findForShare(id).map(RoomTypeEntity::toDomain);
  }

  @Override
  public Optional<CapacityVersion> latestCapacityVersion(UUID roomTypeId) {
    return repository.latestCapacityVersion(roomTypeId).map(CapacityVersionEntity::toDomain);
  }
}
