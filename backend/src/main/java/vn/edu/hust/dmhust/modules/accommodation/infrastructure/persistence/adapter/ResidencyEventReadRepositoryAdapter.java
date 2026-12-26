package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.adapter;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ResidencyEventReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyEvent;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.ResidencyEventEntity;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.jpa.ResidencyEventJpaRepository;

/** History reads through JPA, so the {@code jsonb} values map as on write. */
@Repository
public class ResidencyEventReadRepositoryAdapter implements ResidencyEventReadRepository {

  private final ResidencyEventJpaRepository jpa;
  private final NamedParameterJdbcOperations jdbc;

  public ResidencyEventReadRepositoryAdapter(
      ResidencyEventJpaRepository jpa, NamedParameterJdbcOperations jdbc) {
    this.jpa = jpa;
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F14-007 AC-S2-F14-007-01
  @Override
  public List<ResidencyEvent> historyOf(UUID assignmentId) {
    return jpa.historyOf(assignmentId).stream().map(ResidencyEventEntity::toDomain).toList();
  }

  // TRACE: US-S2-F14-009 AC-S2-F14-009-06 BR-AUTH-04
  @Override
  public Map<UUID, Set<UUID>> roomsOf(Collection<UUID> eventIds) {
    Map<UUID, Set<UUID>> rooms = new HashMap<>();
    if (eventIds.isEmpty()) {
      return rooms;
    }
    jdbc.query(
        "SELECT DISTINCT e.id, a.room_id FROM residency_event e"
            + " LEFT JOIN residency_event t ON t.id = e.target_event_id"
            + " JOIN residency_event side"
            + " ON side.id IN (e.id, e.linked_event_id, t.id, t.linked_event_id)"
            + " JOIN room_assignment a ON a.id = side.assignment_id WHERE e.id IN (:ids)",
        new MapSqlParameterSource("ids", eventIds),
        (RowCallbackHandler)
            r ->
                rooms
                    .computeIfAbsent(r.getObject("id", UUID.class), k -> new HashSet<>())
                    .add(r.getObject("room_id", UUID.class)));
    return rooms;
  }
}
