package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.math.BigDecimal;
import java.sql.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.metering.RolloverEvidenceDecoder;
import vn.edu.hust.dmhust.modules.finance.application.port.read.RoomUtilitySourceReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

@Repository
public class RoomUtilitySourceReadRepositoryAdapter implements RoomUtilitySourceReadRepository {
  private static final ZoneId VIETNAM = BusinessCalendar.defaultZone();
  private static final int MAX_ROWS = 50000;

  /**
   * Assignments are found by their own row or by their current revision's, each through its own
   * predicate: a projection that differs from its revision is refused, not skipped. {@code
   * wanted_room} and {@code wanted_utility} name the side that matched.
   */
  private static final String SOURCES =
      """
      SELECT p.room_id AS wanted_room,p.utility AS wanted_utility,
        a.id AS assignment_id,a.current_revision AS assignment_revision,a.room_id,
        a.effective_from,a.effective_to,m.id AS meter_id,m.utility,m.unit,m.register_identity,
        m.normalized_identity,m.register_limit,
        (ar.id IS NOT NULL AND ar.meter_id=a.meter_id AND ar.room_id=a.room_id
         AND ar.utility=a.utility AND m.utility=a.utility AND ar.effective_from=a.effective_from
         AND ar.effective_to IS NOT DISTINCT FROM a.effective_to
         AND ar.evidence_reference=a.evidence_reference AND ar.recorded_at<=:at) AS assignment_valid,
        t.tariff_revision,t.rate_month,t.price,t.rate_revision,t.tariff_valid,
        r.id AS reading_id,r.current_revision AS reading_revision,r.observed_at,r.register_value,
        (rr.id IS NOT NULL AND rr.revision=r.source_revision AND rr.register_value=r.register_value
         AND rr.observed_at=r.observed_at AND r.unit=m.unit AND e.id IS NOT NULL
         AND e.created_at<=rr.recorded_at AND r.accepted_at<=:at AND rr.recorded_at<=:at) AS reading_valid,
        e.id AS evidence_id,e.kind AS evidence_kind,e.media_type,e.sha256,e.size_bytes,e.actor_id,
        e.created_at,CASE WHEN e.kind='ROLLOVER' THEN e.content ELSE NULL END AS rollover_content
      FROM (
        SELECT c.room_id,c.utility,c.id FROM finance_meter_assignment c
        WHERE c.room_id IN (:rooms) AND c.utility IN (:utilities) AND c.effective_from<:closing
          AND (c.effective_to IS NULL OR c.effective_to>:opening)
        UNION
        SELECT cr.room_id,cr.utility,c.id FROM finance_meter_assignment_revision cr
        JOIN finance_meter_assignment c ON c.id=cr.assignment_id AND c.current_revision=cr.id
        WHERE cr.room_id IN (:rooms) AND cr.utility IN (:utilities) AND cr.effective_from<:closing
          AND (cr.effective_to IS NULL OR cr.effective_to>:opening)
      ) p
      JOIN finance_meter_assignment a ON a.id=p.id
      JOIN finance_meter m ON m.id=a.meter_id
      LEFT JOIN finance_meter_assignment_revision ar ON ar.id=a.current_revision AND ar.assignment_id=a.id
      LEFT JOIN LATERAL (
        SELECT tr.id AS tariff_revision,tr.effective_month AS rate_month,tr.unit_price AS price,
          tr.revision AS rate_revision,
          (tr.effective_month=ft.effective_month AND tr.unit_price=ft.unit_price
           AND tr.recorded_at<=:at) AS tariff_valid
        FROM finance_tariff ft JOIN finance_tariff_revision tr
          ON tr.id=ft.current_revision AND tr.tariff_id=ft.id
        WHERE ft.assignment_scope=a.id AND ft.utility=a.utility
          AND (ft.effective_month<=:month OR tr.effective_month<=:month)
          AND tr.action<>'CANCEL_FUTURE'
        ORDER BY ft.effective_month DESC,ft.id LIMIT 1
      ) t ON TRUE
      LEFT JOIN (finance_reading r
          LEFT JOIN finance_reading_revision rr ON rr.id=r.current_revision AND rr.reading_id=r.id)
        ON r.meter_id=a.meter_id
        AND ((r.observed_at>=GREATEST(a.effective_from,:opening)
          AND r.observed_at<=LEAST(COALESCE(a.effective_to,:closing),:closing))
          OR (rr.observed_at>=GREATEST(a.effective_from,:opening)
            AND rr.observed_at<=LEAST(COALESCE(a.effective_to,:closing),:closing)))
      LEFT JOIN finance_evidence e ON e.id=rr.evidence_reference
      ORDER BY p.room_id,p.utility,a.effective_from,a.id,r.observed_at,r.id LIMIT 50001
      """;

  private final NamedParameterJdbcOperations jdbc;
  private final RolloverEvidenceDecoder decoder;

  private record AssignmentSource(
      UUID id,
      UUID revision,
      UUID room,
      Meter meter,
      Instant from,
      Instant to,
      UUID tariffRevision,
      UtilityTariff.Rate rate) {}

  private record ReadingSource(
      Instant at, BigDecimal value, UUID revision, FinanceEvidence rollover) {}

  private record Row(AssignmentSource assignment, ReadingSource reading) {}

  private record Key(UUID room, Meter.Utility utility) {}

  public RoomUtilitySourceReadRepositoryAdapter(
      NamedParameterJdbcOperations jdbc, ObjectMapper json) {
    this.jdbc = jdbc;
    decoder = new RolloverEvidenceDecoder(json);
  }

  // TRACE: US-S2-F15-005 AC-S2-F15-002-05 AC-S2-F15-002-06 AC-S2-F15-003-02 AC-S2-F15-005-02
  @Override
  public Snapshot read(UUID roomId, Meter.Utility utility, YearMonth month, Instant observedAt) {
    Objects.requireNonNull(roomId);
    Objects.requireNonNull(utility);
    var rows =
        jdbc.query(
            SOURCES,
            parameters(Set.of(roomId), List.of(utility.name()), month, observedAt),
            (rs, n) -> row(rs));
    if (rows.size() > MAX_ROWS)
      throw new IllegalStateException("Room utility source exceeds snapshot bound");
    return snapshot(roomId, utility, month, observedAt, rows);
  }

  // TRACE: US-S2-F15-005 AC-S2-F15-002-05 AC-S2-F15-002-06 AC-S2-F15-003-02 AC-S2-F15-005-02
  @Override
  public Rooms readRooms(Set<UUID> roomIds, YearMonth month, Instant observedAt) {
    var utilities = Meter.Utility.values();
    var rows = new HashMap<Key, List<Row>>();
    var count = new int[1];
    if (!roomIds.isEmpty())
      jdbc.query(
          SOURCES,
          parameters(roomIds, Arrays.stream(utilities).map(Enum::name).toList(), month, observedAt),
          rs -> {
            count[0]++;
            var key =
                new Key(
                    rs.getObject("wanted_room", UUID.class),
                    Meter.Utility.valueOf(rs.getString("wanted_utility")));
            rows.computeIfAbsent(key, ignored -> new ArrayList<>()).add(row(rs));
          });
    // Resolved here and not when a room is asked for, so that a source which cannot be used fails
    // this call as it fails read(). The row bound is per room and utility: beyond it, one by one.
    var snapshots = new HashMap<Key, Snapshot>();
    for (var room : roomIds)
      for (var utility : utilities) {
        var key = new Key(room, utility);
        snapshots.put(
            key,
            count[0] > MAX_ROWS
                ? read(room, utility, month, observedAt)
                : snapshot(room, utility, month, observedAt, rows.getOrDefault(key, List.of())));
      }
    return (room, utility) -> {
      var snapshot = snapshots.get(new Key(room, utility));
      if (snapshot == null) throw new IllegalStateException("Room source was not read");
      return snapshot;
    };
  }

  private static MapSqlParameterSource parameters(
      Set<UUID> rooms, List<String> utilities, YearMonth month, Instant observedAt) {
    Objects.requireNonNull(observedAt);
    var opening = Objects.requireNonNull(month).atDay(1).atStartOfDay(VIETNAM).toInstant();
    var closing = month.plusMonths(1).atDay(1).atStartOfDay(VIETNAM).toInstant();
    if (observedAt.isBefore(closing))
      throw new IllegalArgumentException("Billing month has not ended");
    return new MapSqlParameterSource("rooms", rooms)
        .addValue("utilities", utilities)
        .addValue("opening", Timestamp.from(opening))
        .addValue("closing", Timestamp.from(closing))
        .addValue("month", month.atDay(1))
        .addValue("at", Timestamp.from(observedAt));
  }

  private Snapshot snapshot(
      UUID roomId, Meter.Utility utility, YearMonth month, Instant observedAt, List<Row> rows) {
    var assignments = new LinkedHashMap<UUID, AssignmentSource>();
    var observations = new HashMap<UUID, List<ReadingSource>>();
    for (var row : rows) {
      var assignment = row.assignment();
      var previous = assignments.putIfAbsent(assignment.id(), assignment);
      if (previous != null && !previous.equals(assignment))
        throw new IllegalStateException("Mixed room assignment source");
      if (row.reading() != null)
        observations
            .computeIfAbsent(assignment.id(), ignored -> new ArrayList<>())
            .add(row.reading());
    }
    var segments = new ArrayList<RoomUtilityCharge.Segment>();
    var tariffRevisions = new LinkedHashMap<UUID, UUID>();
    for (var assignment : assignments.values()) {
      var points =
          points(assignment.meter(), observations.getOrDefault(assignment.id(), List.of()));
      segments.add(
          new RoomUtilityCharge.Segment(
              assignment.id(),
              assignment.room(),
              assignment.meter(),
              assignment.from(),
              assignment.to(),
              assignment.revision(),
              points,
              assignment.rate() == null ? List.of() : List.of(assignment.rate())));
      if (assignment.tariffRevision() != null)
        tariffRevisions.put(assignment.id(), assignment.tariffRevision());
    }
    return new Snapshot(roomId, utility, month, observedAt, segments, tariffRevisions);
  }

  private Row row(ResultSet rs) throws SQLException {
    if (!rs.getBoolean("assignment_valid"))
      throw new IllegalStateException(
          "Assignment projection differs from current retained history");
    var meter =
        new Meter(
            rs.getObject("meter_id", UUID.class),
            Meter.Utility.valueOf(rs.getString("utility")),
            rs.getString("unit"),
            rs.getString("register_identity"),
            rs.getString("normalized_identity"),
            rs.getBigDecimal("register_limit"));
    var assignmentId = rs.getObject("assignment_id", UUID.class);
    var tariffRevision = rs.getObject("tariff_revision", UUID.class);
    UtilityTariff.Rate rate = null;
    if (tariffRevision != null) {
      if (!rs.getBoolean("tariff_valid"))
        throw new IllegalStateException("Tariff projection differs from current retained history");
      rate =
          new UtilityTariff.Rate(
              assignmentId,
              meter.utility(),
              rs.getObject("rate_month", LocalDate.class),
              rs.getBigDecimal("price"),
              rs.getLong("rate_revision"),
              false);
    }
    var until = rs.getTimestamp("effective_to");
    var assignment =
        new AssignmentSource(
            assignmentId,
            rs.getObject("assignment_revision", UUID.class),
            rs.getObject("room_id", UUID.class),
            meter,
            rs.getTimestamp("effective_from").toInstant(),
            until == null ? null : until.toInstant(),
            tariffRevision,
            rate);
    if (rs.getObject("reading_id") == null) return new Row(assignment, null);
    if (!rs.getBoolean("reading_valid"))
      throw new IllegalStateException("Reading projection differs from current retained history");
    FinanceEvidence rollover = null;
    if ("ROLLOVER".equals(rs.getString("evidence_kind"))) {
      rollover =
          FinanceEvidence.create(
              rs.getObject("evidence_id", UUID.class),
              FinanceEvidence.Kind.ROLLOVER,
              rs.getString("media_type"),
              rs.getBytes("rollover_content"),
              rs.getObject("actor_id", UUID.class),
              rs.getTimestamp("created_at").toInstant());
      if (!rollover.sha256().equals(rs.getString("sha256"))
          || rollover.sizeBytes() != rs.getLong("size_bytes"))
        throw new IllegalStateException("Corrupt retained rollover evidence");
    }
    return new Row(
        assignment,
        new ReadingSource(
            rs.getTimestamp("observed_at").toInstant(),
            rs.getBigDecimal("register_value"),
            rs.getObject("reading_revision", UUID.class),
            rollover));
  }

  private List<RoomUtilityCharge.Observation> points(Meter meter, List<ReadingSource> readings) {
    var result = new ArrayList<RoomUtilityCharge.Observation>();
    ReadingSource previous = null;
    for (var reading : readings) {
      UUID proofId = null;
      if (reading.rollover() != null) {
        var proof =
            decoder
                .decode(reading.rollover())
                .orElseThrow(
                    () -> new IllegalArgumentException("Unverified retained rollover evidence"));
        if (!proof.meterId().equals(meter.id())
            || !proof.to().equals(reading.at())
            || proof.closing().compareTo(reading.value()) != 0
            || meter.registerLimit() == null
            || proof.registerLimit().compareTo(meter.registerLimit()) != 0
            || (previous != null
                && (!proof.from().equals(previous.at())
                    || proof.opening().compareTo(previous.value()) != 0)))
          throw new IllegalArgumentException(
              "Retained rollover evidence does not match observed interval");
        proofId = proof.evidenceReference();
      }
      result.add(
          new RoomUtilityCharge.Observation(
              reading.at(), reading.value(), reading.revision(), proofId));
      previous = reading;
    }
    return List.copyOf(result);
  }
}
