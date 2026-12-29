package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.*;
import java.util.*;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.MeterAssignmentReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy.Assignment;

@Repository
public class MeterAssignmentReadRepositoryAdapter implements MeterAssignmentReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public MeterAssignmentReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: AC-S2-F15-002-01 AC-S2-F15-002-08
  @Override
  public Optional<MeterPage> forMeter(UUID meterId, int page, int size) {
    return forMeter(meterId, page, size, "effectiveFrom,asc");
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01 AC-S2-F15-002-08
  @Override
  public Optional<MeterPage> forMeter(UUID meterId, int page, int size, String sort) {
    String inside, outside;
    switch (Objects.requireNonNull(sort)) {
      case "effectiveFrom,asc" -> {
        inside = "p.effective_from,p.id";
        outside = "a.effective_from,a.assignment_owner";
      }
      case "effectiveFrom,desc" -> {
        inside = "p.effective_from DESC,p.id";
        outside = "a.effective_from DESC,a.assignment_owner";
      }
      case "id,asc" -> {
        inside = "p.id";
        outside = "a.assignment_owner";
      }
      default -> throw new IllegalArgumentException("Unsupported meter assignment sort");
    }
    Objects.requireNonNull(meterId);
    if (page < 0 || size < 1 || size > 100)
      throw new IllegalArgumentException("Invalid meter assignment page");
    return jdbc.query(
        """
        WITH owner AS (SELECT id FROM finance_meter WHERE id=:meter),
        total AS (SELECT count(*) AS total FROM finance_meter_assignment WHERE meter_id=:meter)
        SELECT o.id AS meter_owner,t.total,a.assignment_owner,a.consistent,a.id,a.assignment_id,
          a.revision,a.meter_id,a.room_id,a.utility,a.effective_from,a.effective_to,
          a.evidence_reference,a.recorded_at,a.actor_id,a.source_correction_id,a.reason
        FROM owner o CROSS JOIN total t
        LEFT JOIN LATERAL (
          SELECT p.id AS assignment_owner,r.*,
            (r.id IS NOT NULL AND p.meter_id=r.meter_id AND p.room_id=r.room_id
             AND p.utility=r.utility AND p.effective_from=r.effective_from
             AND p.effective_to IS NOT DISTINCT FROM r.effective_to
             AND p.evidence_reference=r.evidence_reference) AS consistent
          FROM finance_meter_assignment p LEFT JOIN finance_meter_assignment_revision r
            ON r.id=p.current_revision AND r.assignment_id=p.id
          WHERE p.meter_id=o.id ORDER BY __INNER_ORDER__ LIMIT :limit OFFSET :offset
        ) a ON TRUE ORDER BY __OUTER_ORDER__
        """
            .replace("__INNER_ORDER__", inside)
            .replace("__OUTER_ORDER__", outside),
        new MapSqlParameterSource("meter", meterId)
            .addValue("limit", size)
            .addValue("offset", (long) page * size),
        (ResultSetExtractor<Optional<MeterPage>>)
            rs -> {
              if (!rs.next()) return Optional.empty();
              long total = rs.getLong("total");
              var assignments = new ArrayList<Current>();
              do {
                if (rs.getObject("assignment_owner") != null) {
                  if (!rs.getBoolean("consistent"))
                    throw new IllegalStateException("Inconsistent current assignment revision");
                  assignments.add(
                      new Current(rs.getObject("assignment_owner", UUID.class), revision(rs)));
                }
              } while (rs.next());
              return Optional.of(new MeterPage(meterId, assignments, total, page, size));
            });
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01 AC-S2-F15-002-08
  @Override
  public Optional<Current> find(UUID assignmentId) {
    return jdbc.query(
        """
        SELECT a.id AS assignment_owner,r.*,
          (r.id IS NOT NULL AND a.meter_id=r.meter_id AND a.room_id=r.room_id
           AND a.utility=r.utility AND a.effective_from=r.effective_from
           AND a.effective_to IS NOT DISTINCT FROM r.effective_to
           AND a.evidence_reference=r.evidence_reference) AS consistent
        FROM finance_meter_assignment a LEFT JOIN finance_meter_assignment_revision r
          ON r.id=a.current_revision AND r.assignment_id=a.id WHERE a.id=:id
        """,
        new MapSqlParameterSource("id", Objects.requireNonNull(assignmentId)),
        (ResultSetExtractor<Optional<Current>>)
            rs -> {
              if (!rs.next()) return Optional.empty();
              if (!rs.getBoolean("consistent"))
                throw new IllegalStateException("Inconsistent current assignment revision");
              return Optional.of(new Current(assignmentId, revision(rs)));
            });
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01 AC-S2-F15-002-08
  @Override
  public Optional<Page> history(UUID assignmentId, int page, int size) {
    Objects.requireNonNull(assignmentId);
    if (page < 0 || size < 1 || size > 100)
      throw new IllegalArgumentException("Invalid assignment history page");
    var p =
        new MapSqlParameterSource("id", assignmentId)
            .addValue("limit", size)
            .addValue("offset", (long) page * size);
    return jdbc.query(
        """
        WITH owner AS (SELECT id FROM finance_meter_assignment WHERE id=:id),
        total AS (SELECT count(*) AS total FROM finance_meter_assignment_revision WHERE assignment_id=:id)
        SELECT o.id AS assignment_owner,t.total,r.* FROM owner o CROSS JOIN total t
        LEFT JOIN LATERAL(SELECT * FROM finance_meter_assignment_revision
          WHERE assignment_id=o.id ORDER BY revision,id LIMIT :limit OFFSET :offset) r ON TRUE
        ORDER BY r.revision,r.id
        """,
        p,
        (ResultSetExtractor<Optional<Page>>)
            rs -> {
              if (!rs.next()) return Optional.empty();
              long total = rs.getLong("total");
              var rows = new ArrayList<Revision>();
              do {
                if (rs.getObject("id") != null) rows.add(revision(rs));
              } while (rs.next());
              return Optional.of(new Page(assignmentId, rows, total, page, size));
            });
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01 AC-S2-F15-002-06
  @Override
  public List<Assignment> remainingForReplacement(
      UUID roomId, Set<UUID> meterIds, UUID excludedAssignmentId) {
    Objects.requireNonNull(roomId);
    Objects.requireNonNull(excludedAssignmentId);
    var meters = Set.copyOf(meterIds).stream().sorted().toList();
    if (meters.isEmpty()) throw new IllegalArgumentException("Missing replacement meters");
    var p =
        new MapSqlParameterSource("excluded", excludedAssignmentId)
            .addValue("room", roomId)
            .addValue("meters", meters);
    return List.copyOf(
        jdbc.query(
            """
            SELECT meter_id,room_id,utility,effective_from,effective_to
            FROM finance_meter_assignment
            WHERE id<>:excluded AND (room_id=:room OR meter_id IN (:meters))
            ORDER BY effective_from,id
            """,
            p,
            (rs, n) -> {
              Timestamp to = rs.getTimestamp("effective_to");
              return new Assignment(
                  rs.getObject("meter_id", UUID.class),
                  rs.getObject("room_id", UUID.class),
                  Meter.Utility.valueOf(rs.getString("utility")),
                  rs.getTimestamp("effective_from").toInstant(),
                  to == null ? null : to.toInstant());
            }));
  }

  private Revision revision(ResultSet rs) throws SQLException {
    Timestamp to = rs.getTimestamp("effective_to");
    return new Revision(
        rs.getObject("id", UUID.class),
        rs.getLong("revision"),
        new Assignment(
            rs.getObject("meter_id", UUID.class),
            rs.getObject("room_id", UUID.class),
            Meter.Utility.valueOf(rs.getString("utility")),
            rs.getTimestamp("effective_from").toInstant(),
            to == null ? null : to.toInstant()),
        rs.getObject("evidence_reference", UUID.class),
        rs.getTimestamp("recorded_at").toInstant(),
        rs.getObject("actor_id", UUID.class),
        rs.getObject("source_correction_id", UUID.class),
        rs.getString("reason"));
  }
}
