package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.StaffScopeWriteRepository;

/** JDBC adapter for building assignments (S2-F12 slice S7). */
// TRACE: US-S2-F12-008 AC-S2-F12-008-02 AC-S2-F12-008-06 AC-S2-F12-008-07
@Repository
public class StaffScopeWriteRepositoryAdapter implements StaffScopeWriteRepository {

  private final NamedParameterJdbcOperations jdbc;

  public StaffScopeWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public long lockScope(UUID accountId) {
    MapSqlParameterSource id = new MapSqlParameterSource("id", accountId);
    jdbc.update(
        "INSERT INTO staff_scope (account_id) VALUES (:id) ON CONFLICT (account_id) DO NOTHING",
        id);
    Long revision =
        jdbc.queryForObject(
            "SELECT revision FROM staff_scope WHERE account_id = :id FOR UPDATE", id, Long.class);
    return revision == null ? 0 : revision;
  }

  @Override
  public Set<UUID> openBuildings(UUID accountId) {
    return new HashSet<>(
        jdbc.queryForList(
            "SELECT building_id FROM staff_building_assignment"
                + " WHERE account_id = :id AND ended_at IS NULL",
            new MapSqlParameterSource("id", accountId),
            UUID.class));
  }

  @Override
  public Set<UUID> existingBuildings(Collection<UUID> buildingIds, boolean includeDeleted) {
    if (buildingIds.isEmpty()) {
      return Set.of();
    }
    return new HashSet<>(
        jdbc.queryForList(
            "SELECT id FROM building WHERE id IN (:ids)"
                + (includeDeleted ? "" : " AND is_deleted = false"),
            new MapSqlParameterSource("ids", buildingIds),
            UUID.class));
  }

  @Override
  public void assign(UUID accountId, Collection<UUID> buildingIds, UUID actor, Instant at) {
    List<SqlParameterSource> rows =
        buildingIds.stream()
            .sorted()
            .<SqlParameterSource>map(building ->
                new MapSqlParameterSource()
                    .addValue("id", UUID.randomUUID())
                    .addValue("account", accountId)
                    .addValue("building", building)
                    .addValue("at", Timestamp.from(at))
                    .addValue("by", actor))
            .toList();
    if (rows.isEmpty()) {
      return;
    }
    jdbc.batchUpdate(
        "INSERT INTO staff_building_assignment (id, account_id, building_id, assigned_at,"
            + " assigned_by) VALUES (:id, :account, :building, :at, :by)",
        rows.toArray(SqlParameterSource[]::new));
  }

  @Override
  public int end(
      UUID accountId, Collection<UUID> buildingIds, UUID actor, Instant at, String reason) {
    if (buildingIds.isEmpty()) {
      return 0;
    }
    return jdbc.update(
        "UPDATE staff_building_assignment SET ended_at = :at, ended_by = :by, end_reason = :reason"
            + " WHERE account_id = :id AND ended_at IS NULL AND building_id IN (:buildings)",
        ending(accountId, actor, at, reason).addValue("buildings", buildingIds));
  }

  @Override
  public int endAll(UUID accountId, UUID actor, Instant at, String reason) {
    return jdbc.update(
        "UPDATE staff_building_assignment SET ended_at = :at, ended_by = :by, end_reason = :reason"
            + " WHERE account_id = :id AND ended_at IS NULL",
        ending(accountId, actor, at, reason));
  }

  @Override
  public long advance(UUID accountId) {
    Long revision =
        jdbc.queryForObject(
            "UPDATE staff_scope SET revision = revision + 1, version = version + 1"
                + " WHERE account_id = :id RETURNING revision",
            new MapSqlParameterSource("id", accountId),
            Long.class);
    if (revision == null) {
      throw new IllegalStateException("staff_scope row missing; call lockScope first");
    }
    return revision;
  }

  private static MapSqlParameterSource ending(
      UUID accountId, UUID actor, Instant at, String reason) {
    return new MapSqlParameterSource()
        .addValue("id", accountId)
        .addValue("by", actor)
        .addValue("at", Timestamp.from(at))
        .addValue("reason", reason);
  }
}
