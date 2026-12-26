package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * T012: the database rules of {@code room_assignment} (ERD v1 §7; changeset
 * accommodation-001-room-assignment). Rows here are fixtures: no Sprint 1 operation writes one.
 */
class RoomAssignmentSchemaIT extends PostgresIT {

  private static final LocalDate DAY = LocalDate.of(2026, 11, 21);

  @Autowired JdbcTemplate jdbc;

  private static void refused(Runnable write, String constraint) {
    assertThatThrownBy(write::run)
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining(constraint);
  }

  private UUID room(HousingFixtures fixtures) {
    return fixtures.room(fixtures.building(5), "1", fixtures.roomType(2, DAY), DAY);
  }

  @Test
  @Tag("AC-S1-F04-008-02")
  @Tag("BR-RM-06")
  void onlyTheFourStatusesAreAccepted_fixture() {
    HousingFixtures fixtures = new HousingFixtures(jdbc);
    UUID room = room(fixtures);
    for (String status : new String[] {"ALLOCATED", "CHECKED_IN", "CHECKED_OUT", "CANCELLED"}) {
      fixtures.assignment(room, status, DAY, DAY.plusDays(30));
    }
    refused(() -> fixtures.assignment(room, "RESERVED", DAY, null), "ck_room_assignment_status");
  }

  @Test
  @Tag("AC-S1-F04-008-02")
  @Tag("BR-RM-06")
  void anExpectedEndBeforeTheStartIsRefused_fixture() {
    HousingFixtures fixtures = new HousingFixtures(jdbc);
    UUID room = room(fixtures);
    refused(
        () -> fixtures.assignment(room, "ALLOCATED", DAY, DAY.minusDays(1)),
        "ck_room_assignment_period");
    fixtures.assignment(room, "ALLOCATED", DAY, DAY);
    fixtures.assignment(room, "ALLOCATED", DAY, null);
  }

  @Test
  @Tag("AC-S1-F04-008-02")
  @Tag("BR-RM-06")
  void theRoomAndTheStudentMustExist_fixture() {
    HousingFixtures fixtures = new HousingFixtures(jdbc);
    UUID room = room(fixtures);
    refused(
        () -> fixtures.assignment(UUID.randomUUID(), "ALLOCATED", DAY, null),
        "fk_room_assignment_room");
    refused(
        () ->
            jdbc.update(
                "INSERT INTO room_assignment (id, room_id, student_account_id, status, start_date,"
                    + " effective_start_at, created_at, updated_at)"
                    + " VALUES (?, ?, ?, 'ALLOCATED', ?, now(), now(), now())",
                UUID.randomUUID(),
                room,
                UUID.randomUUID(),
                DAY),
        "fk_room_assignment_student");
  }
}
