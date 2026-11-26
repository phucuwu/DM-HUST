package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.adapter;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.BuildingReadRepository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.BuildingRow;
import vn.edu.hust.dmhust.modules.housing.application.port.read.ReadSlice;
import vn.edu.hust.dmhust.modules.housing.application.port.read.ReadWindow;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;

@Repository
public class BuildingReadRepositoryAdapter implements BuildingReadRepository {

  private static final String BUILDINGS =
      "SELECT b.id,b.code,b.address,b.floor_count,b.status,b.version FROM building b WHERE b.is_deleted=false";

  private static final RowMapper<BuildingRow> BUILDING =
      (r, n) ->
          new BuildingRow(
              r.getObject("id", UUID.class),
              r.getString("code"),
              r.getString("address"),
              r.getInt("floor_count"),
              RecordStatus.valueOf(r.getString("status")),
              r.getLong("version"));

  private final NamedParameterJdbcTemplate jdbc;

  public BuildingReadRepositoryAdapter(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public ReadSlice<BuildingRow> buildings(String status, ReadWindow page) {
    return HousingQuerySupport.page(
        jdbc,
        BUILDINGS + (status == null ? "" : " AND b.status=:status"),
        new MapSqlParameterSource("status", status),
        page,
        BUILDING);
  }

  @Override
  public Optional<BuildingRow> building(UUID id) {
    return HousingQuerySupport.one(
        jdbc, BUILDINGS + " AND b.id=:id", new MapSqlParameterSource("id", id), BUILDING);
  }

  /** The code of a building, deleted or not (rooms never belong to a deleted building). */
  @Override
  public Optional<String> buildingCode(UUID buildingId) {
    return jdbc
        .query(
            "SELECT code FROM building WHERE id = :building",
            new MapSqlParameterSource("building", buildingId),
            (rs, i) -> rs.getString(1))
        .stream()
        .findFirst();
  }
}
