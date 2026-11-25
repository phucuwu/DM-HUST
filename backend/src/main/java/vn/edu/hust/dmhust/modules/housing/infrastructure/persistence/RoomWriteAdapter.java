package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.housing.domain.Room;
import vn.edu.hust.dmhust.modules.housing.domain.Versioned;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.RoomWriteRepository;

@Repository
public class RoomWriteAdapter implements RoomWriteRepository {

  private final RoomRepository repository;

  public RoomWriteAdapter(RoomRepository repository) {
    this.repository = repository;
  }

  @Override
  public Optional<Versioned<Room>> findForUpdate(UUID id) {
    return repository
        .findForUpdate(id)
        .map(entity -> new Versioned<>(entity.toDomain(), entity.getVersion()));
  }

  @Override
  public Optional<UUID> buildingOf(UUID id) {
    return repository.buildingOf(id);
  }
}
