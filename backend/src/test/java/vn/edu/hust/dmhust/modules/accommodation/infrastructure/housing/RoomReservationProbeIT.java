package vn.edu.hust.dmhust.modules.accommodation.infrastructure.housing;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.housing.contract.RoomReservationProbe;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * T045: accommodation's answer to housing's Inactive guard (research R5; ERD v1 §8 revision 3.1).
 * Every reservation row is a fixture: Sprint 1 never writes one (S4-3).
 */
class RoomReservationProbeIT extends PostgresIT {

  private static final LocalDate D = LocalDate.of(2026, 11, 21);

  @Autowired RoomReservationProbe probe;
  @Autowired JdbcTemplate jdbc;

  private HousingFixtures fixtures;

  @BeforeEach
  void fixtures() {
    fixtures = new HousingFixtures(jdbc);
  }

  private UUID roomWith(String status, LocalDate start, LocalDate end) {
    UUID room = fixtures.room(fixtures.building(5), "1", fixtures.roomType(2, D), D);
    fixtures.assignment(room, status, start, end);
    return room;
  }

  @Test
  @Tag("AC-S1-F04-008-11")
  @Tag("BR-RM-06")
  @Tag("BR-RM-49")
  void anOverstayingCheckedInRowBlocks_fixture() {
    assertThat(
            probe.hasBlockingReservation(
                roomWith("CHECKED_IN", D.minusMonths(5), D.minusDays(1)), D))
        .isTrue();
    assertThat(probe.hasBlockingReservation(roomWith("CHECKED_IN", D.minusMonths(1), null), D))
        .isTrue();
  }

  @Test
  @Tag("AC-S1-F04-008-02")
  @Tag("BR-RM-06")
  @Tag("BR-RM-49")
  void aCurrentOrFutureAllocationBlocks_fixture() {
    assertThat(probe.hasBlockingReservation(roomWith("ALLOCATED", D.plusDays(10), null), D))
        .isTrue();
    assertThat(probe.hasBlockingReservation(roomWith("ALLOCATED", D.minusDays(10), D), D))
        .as("ends today: still current")
        .isTrue();
  }

  @Test
  @Tag("AC-S1-F04-008-10")
  @Tag("BR-RM-06")
  @Tag("BR-RM-49")
  void aPastNoShowAllocationDoesNotBlock_fixture() {
    assertThat(
            probe.hasBlockingReservation(
                roomWith("ALLOCATED", D.minusMonths(2), D.minusDays(1)), D))
        .isFalse();
  }

  @Test
  @Tag("AC-S1-F04-008-02")
  @Tag("BR-RM-06")
  @Tag("BR-RM-49")
  void checkedOutAndCancelledRowsNeverBlock_fixture() {
    assertThat(
            probe.hasBlockingReservation(
                roomWith("CHECKED_OUT", D.minusMonths(2), D.plusDays(5)), D))
        .isFalse();
    assertThat(probe.hasBlockingReservation(roomWith("CANCELLED", D.plusDays(5), null), D))
        .isFalse();
    UUID empty = fixtures.room(fixtures.building(5), "1", fixtures.roomType(2, D), D);
    assertThat(probe.hasBlockingReservation(empty, D)).isFalse();
  }
}
