package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.PresenceReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentStatus;
import vn.edu.hust.dmhust.modules.accommodation.domain.ReservationInterval;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomReservation;

@Repository
public class PresenceReadRepositoryAdapter implements PresenceReadRepository {

  private final NamedParameterJdbcOperations jdbc;

  public PresenceReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F14-003 AC-S2-F14-003-02 BR-RM-01
  // TRACE: US-S2-F14-007 AC-S2-F14-007-03
  @Override
  public List<RoomReservation> othersIn(UUID roomId, UUID studentAccountId, Instant from) {
    return jdbc.query(
        "SELECT student_account_id, status, effective_start_at,"
            + " CASE status WHEN 'CHECKED_OUT' THEN greatest(checked_out_at, effective_start_at)"
            + " ELSE reserved_until END AS until FROM room_assignment"
            + " WHERE room_id = :room AND student_account_id <> :student"
            + " AND (status = 'CHECKED_IN'"
            + " OR (status = 'ALLOCATED' AND (reserved_until IS NULL OR reserved_until > :from))"
            + " OR (status = 'CHECKED_OUT' AND checked_out_at > :from))",
        new MapSqlParameterSource("room", roomId)
            .addValue("student", studentAccountId)
            .addValue("from", Timestamp.from(from)),
        (r, n) -> {
          Timestamp until = r.getTimestamp("until");
          return new RoomReservation(
              r.getObject("student_account_id", UUID.class),
              AssignmentStatus.valueOf(r.getString("status")),
              new ReservationInterval(
                  r.getTimestamp("effective_start_at").toInstant(),
                  until == null ? null : until.toInstant()));
        });
  }

  // TRACE: US-S2-F14-003 AC-S2-F14-003-02 BR-RM-01
  // TRACE: US-S2-F14-007 AC-S2-F14-007-03
  @Override
  public Map<UUID, List<RoomReservation>> occupantsOf(Set<UUID> roomIds, Instant from) {
    if (roomIds.isEmpty()) {
      return Map.of();
    }
    Map<UUID, List<RoomReservation>> byRoom = new HashMap<>();
    jdbc.query(
        "SELECT room_id, student_account_id, status, effective_start_at,"
            + " CASE status WHEN 'CHECKED_OUT' THEN greatest(checked_out_at, effective_start_at)"
            + " ELSE reserved_until END AS until FROM room_assignment"
            + " WHERE room_id IN (:rooms)"
            + " AND (status = 'CHECKED_IN'"
            + " OR (status = 'ALLOCATED' AND (reserved_until IS NULL OR reserved_until > :from))"
            + " OR (status = 'CHECKED_OUT' AND checked_out_at > :from))",
        new MapSqlParameterSource("rooms", roomIds).addValue("from", Timestamp.from(from)),
        r -> {
          UUID roomId = r.getObject("room_id", UUID.class);
          Timestamp until = r.getTimestamp("until");
          byRoom
              .computeIfAbsent(roomId, ignored -> new ArrayList<>())
              .add(
                  new RoomReservation(
                      r.getObject("student_account_id", UUID.class),
                      AssignmentStatus.valueOf(r.getString("status")),
                      new ReservationInterval(
                          r.getTimestamp("effective_start_at").toInstant(),
                          until == null ? null : until.toInstant())));
        });
    return byRoom;
  }

  // TRACE: US-S2-F14-003 AC-S2-F14-003-02
  @Override
  public boolean reservedElsewhere(
      UUID studentAccountId, ReservationInterval interval, Set<UUID> except) {
    return exists(
        "status NOT IN ('CANCELLED', 'REVERSED')"
            + " AND tstzrange(effective_start_at, reserved_until, '[)')",
        studentAccountId,
        interval,
        except);
  }

  // TRACE: US-S2-F14-002 AC-S2-F14-002-07
  @Override
  public boolean residentElsewhere(
      UUID studentAccountId, ReservationInterval interval, Set<UUID> except) {
    return exists(
        "status IN ('CHECKED_IN', 'CHECKED_OUT') AND tstzrange(checked_in_at, checked_out_at, '[)')",
        studentAccountId,
        interval,
        except);
  }

  private boolean exists(
      String range, UUID studentAccountId, ReservationInterval interval, Set<UUID> except) {
    Instant until = interval.until();
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM room_assignment WHERE student_account_id = :student"
                + " AND id NOT IN (:except) AND "
                + range
                + " && tstzrange(:from, CAST(:until AS timestamptz), '[)'))",
            new MapSqlParameterSource("student", studentAccountId)
                .addValue("except", except)
                .addValue("from", Timestamp.from(interval.from()))
                .addValue("until", until == null ? null : Timestamp.from(until), Types.TIMESTAMP),
            Boolean.class));
  }
}
