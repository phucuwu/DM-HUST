package vn.edu.hust.dmhust.modules.housing.support;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * Housing rows written straight to the database, for tests (T024). Rows that no Sprint 1 operation
 * can create, namely {@code room_assignment} rows and future-dated {@code room_type_association}
 * rows, are labelled "fixture: Sprint 1 guard only (S4-3)": they prove a guard, never a flow.
 */
public final class HousingFixtures {

  /** A room type with its first capacity version. */
  public record Type(UUID id, UUID capacityVersionId) {}

  private final JdbcTemplate jdbc;

  public HousingFixtures(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /** A unique code or name of at most 20 characters. */
  public static String unique(String prefix) {
    return prefix
        + UUID.randomUUID().toString().replace("-", "").substring(0, 20 - prefix.length());
  }

  public UUID building(String code, int floorCount, String status) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO building (id, code, address, floor_count, status, created_at, updated_at)"
            + " VALUES (?, ?, 'Fixture address', ?, ?, now(), now())",
        id,
        code,
        floorCount,
        status);
    return id;
  }

  public UUID building(int floorCount) {
    return building(unique("B"), floorCount, "ACTIVE");
  }

  public Type roomType(
      String name, int bedCapacity, long monthlyRent, String status, LocalDate on) {
    UUID id = UUID.randomUUID();
    UUID version = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO room_type (id, name, status, created_at, updated_at)"
            + " VALUES (?, ?, ?, now(), now())",
        id,
        name,
        status);
    jdbc.update(
        "INSERT INTO room_type_capacity_version (id, room_type_id, version_number, bed_capacity,"
            + " created_at) VALUES (?, ?, 1, ?, now())",
        version,
        id,
        bedCapacity);
    jdbc.update(
        "INSERT INTO room_type_rent_price (id, room_type_id, monthly_rent, effective_from,"
            + " created_at) VALUES (?, ?, ?, ?, now())",
        UUID.randomUUID(),
        id,
        monthlyRent,
        on);
    return new Type(id, version);
  }

  public Type roomType(int bedCapacity, LocalDate on) {
    return roomType(unique("T"), bedCapacity, 1_000_000L, "ACTIVE", on);
  }

  /** A room with its initial association to {@code type}, effective {@code on}. */
  public UUID room(
      UUID buildingId, String floor, String number, Type type, String status, LocalDate on) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO room (id, building_id, floor, room_number, status, created_at, updated_at)"
            + " VALUES (?, ?, ?, ?, ?, now(), now())",
        id,
        buildingId,
        floor,
        number,
        status);
    association(id, type, on);
    return id;
  }

  public UUID room(UUID buildingId, String floor, Type type, LocalDate on) {
    return room(buildingId, floor, unique("R"), type, "AVAILABLE", on);
  }

  /**
   * An association of {@code room} to {@code type} effective {@code on}. Dated after today it is a
   * pending reassignment: fixture, Sprint 1 guard only (S4-3).
   */
  public void association(UUID roomId, Type type, LocalDate on) {
    jdbc.update(
        "INSERT INTO room_type_association (id, room_id, room_type_id, capacity_version_id,"
            + " effective_from, created_at) VALUES (?, ?, ?, ?, ?, now())",
        UUID.randomUUID(),
        roomId,
        type.id(),
        type.capacityVersionId(),
        on);
  }

  /** An Active Student account with a submitted profile, to hold a reservation. */
  public UUID student() {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account (id, login_email, classification, password_hash,"
            + " must_change_password, created_at, updated_at, version)"
            + " VALUES (?, ?, 'STUDENT', 'fixture-not-a-hash', false, now(), now(), 0)",
        id,
        "housing-" + id + "@example.test");
    jdbc.update(
        "INSERT INTO student (account_id, student_id, full_name, profile_status, submitted_at,"
            + " created_at, updated_at) VALUES (?, ?, 'Fixture Student', 'PENDING', now(), now(),"
            + " now())",
        id,
        unique("S"));
    return id;
  }

  /** A reservation row. Fixture: Sprint 1 guard only (S4-3); no Sprint 1 operation writes one. */
  public UUID assignment(UUID roomId, String status, LocalDate start, LocalDate expectedEnd) {
    return assignment(roomId, student(), status, start, expectedEnd, midnight(start));
  }

  /**
   * A {@code room_assignment} row of {@code studentAccountId}, with the reservation interval and
   * the columns its status needs (S2-F14 data-model §1, §2). {@code at} is the arrival, departure
   * or cancellation instant; an arrived row gets its own stay.
   */
  public UUID assignment(
      UUID roomId,
      UUID studentAccountId,
      String status,
      LocalDate start,
      LocalDate expectedEnd,
      Instant at) {
    UUID id = UUID.randomUUID();
    boolean checkedOut = status.equals("CHECKED_OUT");
    boolean cancelled = status.equals("CANCELLED");
    boolean arrived = checkedOut || status.equals("CHECKED_IN");
    boolean ended = checkedOut || cancelled;
    Timestamp instant = Timestamp.from(at);
    Instant from = midnight(start);
    Instant until = expectedEnd == null ? null : midnight(expectedEnd.plusDays(1));
    if (ended && (until == null || at.isBefore(until))) {
      until = at.isBefore(from) ? from : at;
    }
    UUID stay = null;
    if (!status.equals("ALLOCATED") && !cancelled) {
      stay = UUID.randomUUID();
      jdbc.update(
          "INSERT INTO residency_stay (id, student_account_id, status, opened_at, closed_at,"
              + " created_at, updated_at) VALUES (?, ?, ?, ?, ?, now(), now())",
          stay,
          studentAccountId,
          checkedOut ? "CLOSED" : "OPEN",
          instant,
          checkedOut ? instant : null);
    }
    jdbc.update(
        "INSERT INTO room_assignment (id, room_id, student_account_id, status, start_date,"
            + " expected_end_date, effective_start_at, reserved_until, stay_id, checked_in_at,"
            + " checked_out_at, end_reason, cancelled_at, cancellation_kind, created_at,"
            + " updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, now(), now())",
        id,
        roomId,
        studentAccountId,
        status,
        start,
        expectedEnd,
        Timestamp.from(from),
        until == null ? null : Timestamp.from(until),
        stay,
        arrived ? instant : null,
        checkedOut ? instant : null,
        checkedOut ? "DEPARTURE" : null,
        cancelled ? instant : null,
        cancelled ? "STAFF" : null);
    return id;
  }

  /** 00:00 on {@code date} in the default business zone. */
  private static Instant midnight(LocalDate date) {
    return date.atStartOfDay(ZoneId.of(BusinessCalendar.DEFAULT_ZONE)).toInstant();
  }

  public long count(String table) {
    return jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class);
  }

  public long auditRows(String eventType, Object targetId) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM audit_event WHERE event_type = ? AND target_id = ?",
        Long.class,
        eventType,
        targetId.toString());
  }
}
