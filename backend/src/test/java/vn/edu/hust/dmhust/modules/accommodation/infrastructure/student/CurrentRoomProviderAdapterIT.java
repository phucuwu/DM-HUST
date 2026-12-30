package vn.edu.hust.dmhust.modules.accommodation.infrastructure.student;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.test.context.TestPropertySource;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;
import vn.edu.hust.dmhust.modules.student.contract.CurrentRoomProvider;
import vn.edu.hust.dmhust.modules.student.contract.CurrentRoomProvider.CurrentRoom;

/** AC-S2-F14-008-03: the room the student home may show, with the adapter switched on. */
@TestPropertySource(properties = "dms.accommodation.current-room.enabled=true")
class CurrentRoomProviderAdapterIT extends ResidencyIT {

  private static final LocalDate JAN_31 = FEB_1.minusDays(1);
  private static final LocalDate JUL_15 = LocalDate.of(2027, 7, 15);

  @Autowired private CurrentRoomProvider provider;

  private void assertHolds(UUID student, LocalDate today, UUID expectedRoom) {
    Map<String, Object> label =
        jdbc.queryForMap(
            "SELECT b.code, r.room_number FROM room r JOIN building b ON b.id = r.building_id"
                + " WHERE r.id = ?",
            expectedRoom);
    assertThat(provider.forAccount(student, today))
        .contains(new CurrentRoom((String) label.get("code"), (String) label.get("room_number")));
  }

  private void assertNoRoom(UUID student, LocalDate today) {
    assertThat(provider.forAccount(student, today)).isEmpty();
  }

  @Test
  @Tag("AC-S2-F14-008-03")
  @Tag("BR-RM-40")
  void anAllocatedRoomIsCurrentFromItsFirstToItsLastDay() {
    UUID student = studentOf(allocated(room));

    assertNoRoom(student, JAN_31);
    assertHolds(student, FEB_1, room);
    assertHolds(student, JUN_30, room);
    assertNoRoom(student, JUL_1);
    assertNoRoom(studying(), FEB_1);
  }

  @Test
  @Tag("AC-S2-F14-008-03")
  @Tag("BR-RM-40")
  void aResidentPastTheExpectedEndStillHasTheirRoomUntilTheyLeave() {
    UUID stay = resident(room);
    UUID student = studentOf(stay);

    assertHolds(student, JUL_15, room);

    clock.set(hanoi(JUL_15, 9));
    checkOut(stay, null);
    assertNoRoom(student, JUL_15);
  }

  @Test
  @Tag("AC-S2-F14-008-03")
  @Tag("BR-RM-40")
  void anOverstayingResidentWithANextRoomIsStillInTheFirstOne() {
    UUID student = studying();
    UUID first = allocated(room, student, FEB_1, JUN_30);
    UUID nextRoom = room(1);
    UUID next = allocated(nextRoom, student, JUL_1, DEC_31);
    clock.set(ARRIVAL);
    checkIn(first, null);

    assertHolds(student, JUL_1, room);

    clock.set(hanoi(JUL_1, 9));
    checkIn(next, null);
    assertHolds(student, JUL_1, nextRoom);
  }

  @Test
  @Tag("AC-S2-F14-008-03")
  @Tag("BR-RM-40")
  void aCancellationAMoveAndAReversalChangeTheCurrentRoom() {
    UUID cancelled = allocated(room);
    UUID other = studentOf(cancelled);
    cancel(cancelled);
    assertNoRoom(other, FEB_1);

    UUID stay = resident(room);
    UUID student = studentOf(stay);
    UUID target = room(1);
    clock.set(hanoi(FEB_1, 12));

    UUID moved = transfer(stay, target, null).created().assignment().id();
    assertHolds(student, FEB_1, target);
    reverse(event(moved, "TRANSFERRED_IN"));
    assertHolds(student, FEB_1, room);
  }

  @Test
  void theAdapterIsOffUnlessTheHomeContractTurnsItOn() {
    new ApplicationContextRunner()
        .withUserConfiguration(CurrentRoomProviderAdapter.class)
        .run(context ->
            assertThat(context).hasNotFailed().doesNotHaveBean(CurrentRoomProvider.class));
  }
}
