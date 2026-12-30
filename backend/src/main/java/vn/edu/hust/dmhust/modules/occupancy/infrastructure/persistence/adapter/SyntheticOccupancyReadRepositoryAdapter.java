package vn.edu.hust.dmhust.modules.occupancy.infrastructure.persistence.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.occupancy.application.port.read.CapacityHistoryRow;
import vn.edu.hust.dmhust.modules.occupancy.application.port.read.OccupancyReadRepository;
import vn.edu.hust.dmhust.modules.occupancy.application.port.read.OccupancyScope;
import vn.edu.hust.dmhust.modules.occupancy.application.port.read.RentHistoryRow;
import vn.edu.hust.dmhust.modules.occupancy.application.port.read.RoomFactsRow;
import vn.edu.hust.dmhust.modules.occupancy.domain.Occupancy.Stay;

/** Reads only the separately installed synthetic fixture with one PostgreSQL statement snapshot. */
@Repository
@Profile("(local | test) & !prod & !production & !shared-dev")
@ConditionalOnProperty(name = "dms.occupancy.synthetic", havingValue = "true")
public class SyntheticOccupancyReadRepositoryAdapter implements OccupancyReadRepository {
  private final JdbcTemplate jdbc;

  public SyntheticOccupancyReadRepositoryAdapter(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public String source() {
    return "SYNTHETIC_DEV_ONLY";
  }

  private static final String QUERY =
      """
      SELECT r.id, r.building, r.floor, r.number, r.status, r.reservations_known, r.physical_known,
             v.type_name, v.type_status, v.beds, s.id AS stay_id, s.starts_at, s.expected_end,
             s.checked_in, s.checked_out, s.cancelled
      FROM occupancy_demo.room r
      LEFT JOIN LATERAL (
        SELECT a.version_id FROM occupancy_demo.association a
        WHERE a.room_id = r.id AND a.effective_at <= ?
        ORDER BY a.effective_at DESC LIMIT 1
      ) effective ON true
      LEFT JOIN occupancy_demo.capacity_version v ON v.id = effective.version_id
      LEFT JOIN occupancy_demo.stay s ON s.room_id = r.id
      WHERE (? OR EXISTS (
        SELECT 1 FROM occupancy_demo.staff_building g WHERE g.account_id = ? AND g.building = r.building
      ))
        AND (CAST(? AS text) IS NULL OR r.building = ?)
        AND (CAST(? AS text) IS NULL OR r.status = ?)
      ORDER BY r.building, r.floor, r.number, r.id, s.id
      """;

  // TRACE: US-S1-F05-001 AC-S1-F05-001-06 BR-RM-39 BR-RM-56 BR-RT-19
  // TRACE: US-S1-F05-001 AC-S1-F05-001-08 BR-RM-40 BR-RM-56
  // TRACE: US-S1-F05-002 AC-S1-F05-002-05 BR-AUTH-04 BR-AUTH-49
  @Override
  public List<RoomFactsRow> rooms(
      Instant reference, OccupancyScope scope, String building, String roomStatus) {
    String demoStatus = toDemoRoomStatus(roomStatus);
    try {
      return jdbc.query(
          QUERY,
          (ResultSetExtractor<List<RoomFactsRow>>) this::readRooms,
          Timestamp.from(reference),
          scope.campus(),
          scope.accountId(),
          building,
          building,
          demoStatus,
          demoStatus);
    } catch (DataAccessException ex) {
      throw sourceFailure(ex);
    }
  }

  private RuntimeException sourceFailure(DataAccessException ex) {
    if (ex instanceof DataAccessResourceFailureException
        || (ex.getMostSpecificCause() instanceof SQLException sql
            && ("42P01".equals(sql.getSQLState()) || "3F000".equals(sql.getSQLState()))))
      return new Unavailable(ex);
    return ex;
  }

  private static final String SCOPED_HISTORY =
      """
      WITH versions AS (
        SELECT r.id, r.building, r.floor, r.number, a.effective_at, v.type_name, v.beds
        FROM occupancy_demo.room r
        JOIN occupancy_demo.association a ON a.room_id = r.id
        JOIN occupancy_demo.capacity_version v ON v.id = a.version_id
        WHERE (? OR EXISTS (SELECT 1 FROM occupancy_demo.staff_building g
                            WHERE g.account_id = ? AND g.building = r.building))
          AND (CAST(? AS text) IS NULL OR r.building = ?)
      )
      """;

  @Override
  public List<CapacityHistoryRow> capacities(OccupancyScope scope, String building) {
    return history(
        """
        SELECT * FROM versions ORDER BY building, floor, number, effective_at
        """,
        scope,
        building,
        (r, n) ->
            new CapacityHistoryRow(
                r.getString("building"),
                r.getInt("floor"),
                r.getString("number"),
                r.getString("type_name"),
                instant(r, "effective_at"),
                r.getInt("beds")));
  }

  @Override
  public List<RentHistoryRow> rents(OccupancyScope scope, String building) {
    return history(
        """
        , marked AS (
          SELECT *, lag(type_name) OVER (PARTITION BY id ORDER BY effective_at) AS previous_type FROM versions
        ), periods AS (
          SELECT *, lead(effective_at) OVER (PARTITION BY id ORDER BY effective_at) AS until
          FROM marked WHERE previous_type IS DISTINCT FROM type_name
        ), rates AS (
          SELECT *, lead(effective_at) OVER (PARTITION BY type_name ORDER BY effective_at) AS until
          FROM occupancy_demo.type_rent
        )
        SELECT p.building,p.floor,p.number,p.type_name,
               greatest(p.effective_at,r.effective_at) AS starts,r.monthly_vnd
        FROM periods p JOIN rates r ON r.type_name=p.type_name
          AND (p.until IS NULL OR r.effective_at < p.until)
          AND (r.until IS NULL OR p.effective_at < r.until)
        ORDER BY p.building,p.floor,p.number,starts
        """,
        scope,
        building,
        (r, n) ->
            new RentHistoryRow(
                r.getString("building"),
                r.getInt("floor"),
                r.getString("number"),
                r.getString("type_name"),
                instant(r, "starts"),
                r.getBigDecimal("monthly_vnd")));
  }

  private <T> List<T> history(
      String query, OccupancyScope scope, String building, RowMapper<T> mapper) {
    try {
      return jdbc.query(
          SCOPED_HISTORY + query, mapper, scope.campus(), scope.accountId(), building, building);
    } catch (DataAccessException ex) {
      throw sourceFailure(ex);
    }
  }

  private List<RoomFactsRow> readRooms(ResultSet rows) throws SQLException {
    var result = new ArrayList<RoomFactsRow>();
    boolean more = rows.next();
    while (more) {
      int room = rows.getInt("id");
      var stays = new ArrayList<Stay>();
      String building = rows.getString("building"),
          number = rows.getString("number"),
          status = rows.getString("status");
      int floor = rows.getInt("floor");
      String type = rows.getString("type_name"), typeStatus = rows.getString("type_status");
      Integer capacity = rows.getObject("beds", Integer.class);
      boolean reservationsKnown = rows.getBoolean("reservations_known"),
          physicalKnown = rows.getBoolean("physical_known");
      do {
        if (rows.getObject("stay_id") != null) {
          stays.add(
              new Stay(
                  instant(rows, "starts_at"),
                  rows.getObject("expected_end", LocalDate.class),
                  instant(rows, "checked_in"),
                  instant(rows, "checked_out"),
                  instant(rows, "cancelled")));
        }
        more = rows.next();
      } while (more && rows.getInt("id") == room);
      result.add(
          new RoomFactsRow(
              null,
              building,
              floor,
              number,
              fromDemoRoomStatus(status),
              type,
              fromDemoTypeStatus(typeStatus),
              capacity,
              reservationsKnown,
              physicalKnown,
              stays));
    }
    return result;
  }

  private static String toDemoRoomStatus(String canonical) {
    if (canonical == null) {
      return null;
    }
    return switch (canonical) {
      case "AVAILABLE" -> "Available";
      case "UNDER_MAINTENANCE" -> "UnderMaintenance";
      case "INACTIVE" -> "Inactive";
      default -> canonical;
    };
  }

  private static String fromDemoRoomStatus(String demo) {
    if (demo == null) {
      return null;
    }
    return switch (demo) {
      case "Available" -> "AVAILABLE";
      case "UnderMaintenance" -> "UNDER_MAINTENANCE";
      case "Inactive" -> "INACTIVE";
      default -> demo;
    };
  }

  private static String fromDemoTypeStatus(String demo) {
    if (demo == null) {
      return null;
    }
    return switch (demo) {
      case "Active" -> "ACTIVE";
      case "Inactive" -> "INACTIVE";
      default -> demo;
    };
  }

  private static Instant instant(ResultSet rows, String column) throws SQLException {
    Timestamp value = rows.getTimestamp(column);
    return value == null ? null : value.toInstant();
  }
}
