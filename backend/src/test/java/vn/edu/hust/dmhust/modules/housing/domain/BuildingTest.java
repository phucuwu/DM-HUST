package vn.edu.hust.dmhust.modules.housing.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** T025: the building rules of US-S1-F04-001 without a database. */
class BuildingTest {

  private static Building active(int floorCount) {
    return Building.create(UUID.randomUUID(), "B1", "1 Dai Co Viet", floorCount);
  }

  private static HousingError errorOf(Runnable action) {
    try {
      action.run();
    } catch (HousingRuleException e) {
      return e.error();
    }
    throw new AssertionError("expected a HousingRuleException");
  }

  @Test
  @Tag("AC-S1-F04-001-01")
  void creationNeedsACodeAnAddressAndAPositiveFloorCount() {
    Building building = active(5);
    assertThat(building.status()).isEqualTo(RecordStatus.ACTIVE);
    assertThat(building.floorCount()).isEqualTo(5);

    UUID id = UUID.randomUUID();
    assertThat(errorOf(() -> Building.create(id, " ", "addr", 5))).isEqualTo(HousingError.INVALID);
    assertThat(errorOf(() -> Building.create(id, "B2", null, 5))).isEqualTo(HousingError.INVALID);
    assertThat(errorOf(() -> Building.create(id, "B2", "addr", 0))).isEqualTo(HousingError.INVALID);
    assertThat(errorOf(() -> Building.create(id, "B2", "addr", -1)))
        .isEqualTo(HousingError.INVALID);
    assertThat(errorOf(() -> Building.create(id, "B2", "addr", null)))
        .isEqualTo(HousingError.INVALID);
  }

  @Test
  @Tag("AC-S1-F04-001-02")
  void theFloorCountNeverDropsBelowTheHighestUsedFloorComparedAsIntegers() {
    Building building = active(12);

    assertThatThrownBy(() -> building.edit(null, null, 9, 10))
        .isInstanceOf(HousingRuleException.class)
        .extracting(e -> ((HousingRuleException) e).error())
        .isEqualTo(HousingError.FLOOR_COUNT_BELOW_USED_FLOOR);
    assertThat(building.floorCount()).isEqualTo(12);

    Changes changes = building.edit(null, null, 10, 10);
    assertThat(changes.newValues()).containsEntry("floorCount", 10);
    assertThat(changes.oldValues()).containsEntry("floorCount", 12);
    assertThat(building.floorCount()).isEqualTo(10);
  }

  @Test
  @Tag("AC-S1-F04-001-02")
  void anEditThatChangesNothingIsANoOp() {
    Building building = active(5);
    assertThat(building.edit("B1", " 1 Dai Co Viet ", 5, 3).isEmpty()).isTrue();
    assertThat(building.edit(null, null, null, 3).isEmpty()).isTrue();
  }

  @Test
  @Tag("AC-S1-F04-001-03")
  void deactivationNeedsEveryRoomInactiveAndReactivationLeavesRoomsAlone() {
    Building building = active(5);

    assertThat(errorOf(() -> building.deactivate(true)))
        .isEqualTo(HousingError.BUILDING_HAS_ACTIVE_ROOMS);
    assertThat(building.status()).isEqualTo(RecordStatus.ACTIVE);

    assertThat(building.deactivate(false)).isTrue();
    assertThat(building.status()).isEqualTo(RecordStatus.INACTIVE);
    assertThat(building.deactivate(false)).as("repeat is a no-op").isFalse();
    assertThat(errorOf(building::requireActive)).isEqualTo(HousingError.BUILDING_INACTIVE);

    // Reactivation takes no room argument: it cannot change any room.
    assertThat(building.reactivate()).isTrue();
    assertThat(building.status()).isEqualTo(RecordStatus.ACTIVE);
    assertThat(building.reactivate()).as("repeat is a no-op").isFalse();
  }

  @Test
  @Tag("AC-S1-F04-001-04")
  void deletionIsRefusedWhenTheBuildingHasAnyRoom() {
    Building building = active(5);
    assertThat(errorOf(() -> building.requireDeletable(true)))
        .isEqualTo(HousingError.BUILDING_HAS_ROOMS);
    building.requireDeletable(false);
  }

  @Test
  @Tag("AC-S1-F04-001-07")
  void codeAndAddressAreTrimmedAndLengthChecked() {
    Building building = Building.create(UUID.randomUUID(), " B1 ", "  1 Dai Co Viet ", 5);
    assertThat(building.code()).isEqualTo("B1");
    assertThat(building.address()).isEqualTo("1 Dai Co Viet");

    UUID id = UUID.randomUUID();
    Building.create(id, "x".repeat(20), "a".repeat(500), 1);
    assertThat(errorOf(() -> Building.create(id, "x".repeat(21), "addr", 1)))
        .isEqualTo(HousingError.INVALID);
    assertThat(errorOf(() -> Building.create(id, "B9", "a".repeat(501), 1)))
        .isEqualTo(HousingError.INVALID);
    assertThat(Building.create(id, " " + "x".repeat(20) + " ", "addr", 1).code()).hasSize(20);
  }
}
