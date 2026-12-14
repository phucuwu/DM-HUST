package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.time.LocalDate;
import java.util.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.MeterReplacementReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy.Assignment;

/** Finance-only protected source discovery under the command's sorted meter guards. */
@Repository
public final class MeterReplacementReadRepositoryAdapter implements MeterReplacementReadRepository {
  private final NamedParameterJdbcOperations jdbc;
  private final ObjectReader reader;

  public MeterReplacementReadRepositoryAdapter(
      NamedParameterJdbcOperations jdbc, ObjectMapper json) {
    this.jdbc = Objects.requireNonNull(jdbc);
    reader = Objects.requireNonNull(json).readerFor(JsonNode.class);
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01 AC-S2-F15-002-06
  @Override
  public List<Assignment> remaining(UUID roomId, Set<UUID> meters, UUID excluded) {
    if (meters.size() != 2) throw new IllegalArgumentException("Two source meters required");
    return jdbc.query(
        """
        SELECT a.*, (r.id IS NOT NULL AND r.assignment_id=a.id AND r.meter_id=a.meter_id
          AND r.room_id=a.room_id AND r.utility=a.utility AND r.effective_from=a.effective_from
          AND r.effective_to IS NOT DISTINCT FROM a.effective_to
          AND r.evidence_reference=a.evidence_reference) AS consistent
        FROM finance_meter_assignment a LEFT JOIN finance_meter_assignment_revision r ON r.id=a.current_revision
        WHERE a.id<>:excluded AND (a.room_id=:room OR a.meter_id IN (:meters)) ORDER BY a.id
        """,
        new MapSqlParameterSource("room", roomId)
            .addValue("meters", Set.copyOf(meters))
            .addValue("excluded", excluded),
        (rs, n) -> {
          if (!rs.getBoolean("consistent"))
            throw new IllegalStateException("Inconsistent remaining assignment history");
          var to = rs.getTimestamp("effective_to");
          return new Assignment(
              rs.getObject("meter_id", UUID.class),
              rs.getObject("room_id", UUID.class),
              Meter.Utility.valueOf(rs.getString("utility")),
              rs.getTimestamp("effective_from").toInstant(),
              to == null ? null : to.toInstant());
        });
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-06
  @Override
  public boolean hasProtectedBasis(
      UUID room, Meter.Utility utility, LocalDate from, LocalDate until) {
    Objects.requireNonNull(room);
    Objects.requireNonNull(utility);
    Objects.requireNonNull(from);
    if (from.getDayOfMonth() != 1
        || (until != null && (until.getDayOfMonth() != 1 || !until.isAfter(from))))
      throw new IllegalArgumentException("Invalid affected month interval");
    var p =
        new MapSqlParameterSource("room", room)
            .addValue("kind", utility.name())
            .addValue("from", from)
            .addValue("until", until, java.sql.Types.DATE);
    Boolean posted =
        jdbc.queryForObject(
            """
            SELECT EXISTS(SELECT 1 FROM finance_invoice_line WHERE room_id=:room AND kind=:kind
              AND service_month>=:from AND (:until IS NULL OR service_month<:until))
            """,
            p,
            Boolean.class);
    if (Boolean.TRUE.equals(posted)) return true;
    var bases =
        jdbc.query(
            """
            SELECT r.basis_json::text AS basis, (r.id IS NOT NULL AND r.result_id=m.id
              AND r.revision=m.revision AND r.state=m.state) AS consistent
            FROM finance_month_result m LEFT JOIN finance_month_result_revision r ON r.id=m.current_revision_id
            WHERE m.state='NO_CHARGE' AND m.billing_month>=:from
              AND (:until IS NULL OR m.billing_month<:until) ORDER BY m.id
            """,
            p,
            (rs, n) -> {
              if (!rs.getBoolean("consistent"))
                throw new IllegalStateException("Inconsistent final month result");
              return rs.getString("basis");
            });
    for (var basis : bases) {
      JsonNode value = reader.readValue(basis);
      var version = value.get("version");
      var lines = value.get("lines");
      // Unknown historical evidence cannot prove that this source was unrelated.
      if (version == null
          || !version.isString()
          || !version.stringValue().equals("F15-SOURCE-ADMISSION-v1")
          || lines == null
          || !lines.isArray()) return true;
      for (var line : lines) {
        var lineRoom = line.get("roomId");
        var kind = line.get("kind");
        if (lineRoom == null || !lineRoom.isString() || kind == null || !kind.isString())
          return true;
        UUID actualRoom;
        try {
          actualRoom = UUID.fromString(lineRoom.stringValue());
        } catch (IllegalArgumentException bad) {
          return true;
        }
        if (!Set.of("RENT", "ELECTRICITY", "WATER").contains(kind.stringValue())) return true;
        if (actualRoom.equals(room) && utility.name().equals(kind.stringValue())) return true;
      }
    }
    return false;
  }
}
