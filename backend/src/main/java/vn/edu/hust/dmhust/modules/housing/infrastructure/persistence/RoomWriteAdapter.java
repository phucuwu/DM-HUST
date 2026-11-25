package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.housing.domain.Room;
import vn.edu.hust.dmhust.modules.housing.domain.Versioned;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.RoomWriteRepository;

@Repository
public class RoomWriteAdapter implements RoomWriteRepository {

  private final RoomRepository repository;
  private final NamedParameterJdbcTemplate jdbc;

  public RoomWriteAdapter(RoomRepository repository, NamedParameterJdbcTemplate jdbc) {
    this.repository = repository;
    this.jdbc = jdbc;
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

  @Override
  public boolean numberTaken(UUID buildingId, String number, UUID exceptId) {
    Boolean found =
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM room WHERE building_id = :building"
                + " AND lower(room_number) = lower(:number) AND id <> :except)",
            new MapSqlParameterSource("building", buildingId)
                .addValue("number", number)
                .addValue("except", exceptId),
            Boolean.class);
    return Boolean.TRUE.equals(found);
  }
}
