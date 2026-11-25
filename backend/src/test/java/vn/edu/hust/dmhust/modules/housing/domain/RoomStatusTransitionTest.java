package vn.edu.hust.dmhust.modules.housing.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.edu.hust.dmhust.modules.housing.domain.RoomStatus.AVAILABLE;
import static vn.edu.hust.dmhust.modules.housing.domain.RoomStatus.INACTIVE;
import static vn.edu.hust.dmhust.modules.housing.domain.RoomStatus.UNDER_MAINTENANCE;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.platform.error.DomainException;

/** T044: every pair of the Sprint 1 room status table (data-model.md §3). */
class RoomStatusTransitionTest {

  private static final BooleanSupplier NO_RESERVATION = () -> false;
  private static final BooleanSupplier RESERVED = () -> true;

  private static Object outcome(
      RoomStatus from, RoomStatus to, boolean buildingActive, BooleanSupplier blocking) {
    try {
      return from.moveTo(to, buildingActive, blocking);
    } catch (DomainException e) {
      return e.code();
    }
  }

  @Test
  @Tag("AC-S1-F04-008-01")
  @Tag("BR-RM-08")
  @Tag("BR-RM-09")
  @Tag("BR-RM-38")
  void availableToUnderMaintenanceIsAlwaysAllowed() {
    AtomicBoolean asked = new AtomicBoolean();
    BooleanSupplier reservations = () -> asked.getAndSet(true);
    assertThat(outcome(AVAILABLE, UNDER_MAINTENANCE, true, reservations))
        .isEqualTo(RoomStatus.Transition.CHANGE);
    assertThat(asked).as("occupancy is not consulted").isFalse();
  }

  @Test
  @Tag("AC-S1-F04-008-02")
  @Tag("BR-RM-06")
  @Tag("BR-RM-49")
  void inactiveIsRefusedWhileABlockingReservationExists() {
    assertThat(outcome(AVAILABLE, INACTIVE, true, RESERVED))
        .isEqualTo(HousingError.ROOM_HAS_RESERVATIONS.name());
    assertThat(outcome(UNDER_MAINTENANCE, INACTIVE, true, RESERVED))
        .isEqualTo(HousingError.ROOM_HAS_RESERVATIONS.name());
    assertThat(outcome(AVAILABLE, INACTIVE, true, NO_RESERVATION))
        .isEqualTo(RoomStatus.Transition.CHANGE);
    assertThat(outcome(UNDER_MAINTENANCE, INACTIVE, true, NO_RESERVATION))
        .isEqualTo(RoomStatus.Transition.CHANGE);
  }

  @Test
  @Tag("AC-S1-F04-008-03")
  @Tag("BR-RM-50")
  @Tag("BR-RM-51")
  void availableNeedsCompletedMaintenanceWhichSprintOneDoesNotHave() {
    assertThat(outcome(UNDER_MAINTENANCE, AVAILABLE, true, NO_RESERVATION))
        .isEqualTo(HousingError.MAINTENANCE_COMPLETION_REQUIRED.name());
    assertThat(outcome(INACTIVE, AVAILABLE, true, NO_RESERVATION))
        .isEqualTo(HousingError.MAINTENANCE_COMPLETION_REQUIRED.name());
  }

  @Test
  @Tag("AC-S1-F04-008-04")
  @Tag("BR-RM-38")
  void noRoomLeavesInactiveWhileItsBuildingIsInactive() {
    assertThat(outcome(INACTIVE, UNDER_MAINTENANCE, true, NO_RESERVATION))
        .isEqualTo(RoomStatus.Transition.CHANGE);
    assertThat(outcome(INACTIVE, UNDER_MAINTENANCE, false, NO_RESERVATION))
        .isEqualTo(HousingError.BUILDING_INACTIVE.name());
    assertThat(outcome(INACTIVE, AVAILABLE, false, NO_RESERVATION))
        .isEqualTo(HousingError.BUILDING_INACTIVE.name());
  }

  @Test
  @Tag("AC-S1-F04-008-05")
  @Tag("BR-RM-38")
  void theCurrentStatusAgainIsANoOp() {
    for (RoomStatus status : RoomStatus.values()) {
      assertThat(outcome(status, status, true, RESERVED)).isEqualTo(RoomStatus.Transition.NO_OP);
      assertThat(outcome(status, status, false, RESERVED)).isEqualTo(RoomStatus.Transition.NO_OP);
    }
  }
}
