package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.adapter;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.StaffAssignmentRow;
import vn.edu.hust.dmhust.modules.housing.application.port.read.StaffScopeReadRepository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.StaffScopeRow;

/** JDBC adapter for Accommodation Staff scope reads (S2-F12 slice S7, contract C-03). */
// TRACE: US-S2-F12-008 AC-S2-F12-008-01 AC-S2-F12-008-04
@Repository
public class StaffScopeReadRepositoryAdapter implements StaffScopeReadRepository {

  /** One statement, so the buildings and the revision come from one snapshot. */
  private static final String SCOPE =
      "SELECT COALESCE((SELECT revision FROM staff_scope WHERE account_id = :id), 0) AS revision,"
          + " ARRAY(SELECT building_id FROM staff_building_assignment"
          + " WHERE account_id = :id AND ended_at IS NULL) AS buildings";

  /**
   * Two tries settle the race of {@link #lockedScopeOf}: the application commits a first assignment
   * together with its scope row and never deletes that row, so whoever read the assignment finds
   * the row on the next try.
   */
  private static final int LOCK_TRIES = 2;

  private final NamedParameterJdbcOperations jdbc;

  public StaffScopeReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public StaffScopeRow scopeOf(UUID accountId) {
    return jdbc.queryForObject(
        SCOPE, new MapSqlParameterSource("id", accountId), (rs, i) -> scope(rs));
  }

  @Override
  public StaffScopeRow lockedScopeOf(UUID accountId) {
    MapSqlParameterSource id = new MapSqlParameterSource("id", accountId);
    for (int attempt = 0; attempt < LOCK_TRIES; attempt++) {
      boolean locked =
          !jdbc.queryForList(
                  "SELECT account_id FROM staff_scope WHERE account_id = :id FOR SHARE",
                  id,
                  UUID.class)
              .isEmpty();
      StaffScopeRow scope = jdbc.queryForObject(SCOPE, id, (rs, i) -> scope(rs));
      // Without a staff_scope row there was nothing to lock. An empty scope then has nothing to
      // protect; a non-empty one means a first assignment committed in between (it creates the
      // row under lock first), so lock that row and read again.
      if (locked || scope.buildings().isEmpty()) {
        return scope;
      }
    }
    // Not contention: trying again cannot help. The next building change creates the row.
    throw new IllegalStateException(
        "Account " + accountId + " has open building assignments but no staff_scope row to lock");
  }

  @Override
  public List<StaffAssignmentRow> assignmentsOf(Collection<UUID> accountIds) {
    if (accountIds.isEmpty()) {
      return List.of();
    }
    return jdbc.query(
        "SELECT a.account_id, a.building_id, b.code FROM staff_building_assignment a"
            + " JOIN building b ON b.id = a.building_id"
            + " WHERE a.account_id IN (:ids) AND a.ended_at IS NULL ORDER BY b.code, b.id",
        new MapSqlParameterSource("ids", accountIds),
        (rs, i) ->
            new StaffAssignmentRow(
                rs.getObject("account_id", UUID.class),
                rs.getObject("building_id", UUID.class),
                rs.getString("code")));
  }

  @Override
  public Set<UUID> assignedTo(Collection<UUID> buildingIds) {
    if (buildingIds.isEmpty()) {
      return Set.of();
    }
    return new HashSet<>(
        jdbc.queryForList(
            "SELECT DISTINCT account_id FROM staff_building_assignment"
                + " WHERE building_id IN (:ids) AND ended_at IS NULL",
            new MapSqlParameterSource("ids", buildingIds),
            UUID.class));
  }

  private static StaffScopeRow scope(ResultSet rs) throws SQLException {
    Set<UUID> buildings = new HashSet<>();
    Array array = rs.getArray("buildings");
    if (array != null) {
      for (Object id : (Object[]) array.getArray()) {
        buildings.add((UUID) id);
      }
      array.free();
    }
    return new StaffScopeRow(buildings, rs.getLong("revision"));
  }
}
