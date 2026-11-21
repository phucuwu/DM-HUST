package vn.edu.hust.dmhust.modules.housing.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.housing.support.HousingWebIT;

/** T056: POST /api/room-types/{roomTypeId}/capacity-versions (PR-RT-04; BR-RT-18). */
class ReviseCapacityApiIT extends HousingWebIT {

  private Response revise(UUID type, int capacity) {
    return post(
        "/api/room-types/" + type + "/capacity-versions", "{\"bedCapacity\":" + capacity + "}");
  }

  private String versions(UUID type) {
    return String.join(
        ",",
        jdbc.queryForList(
            "SELECT version_number || ':' || bed_capacity FROM room_type_capacity_version"
                + " WHERE room_type_id = ? ORDER BY version_number",
            String.class,
            type));
  }

  @Test
  @Tag("AC-S1-F04-004-01")
  @Tag("BR-RT-18")
  @Tag("BR-RT-19")
  @Tag("BR-RT-29")
  @Tag("BR-RT-30")
  void anUnreferencedTypeGetsTheNextVersionAndKeepsItsStatus() {
    UUID active = createRoomType(unique("U"), 4, 1_000_000);
    Response revised = revise(active, 6);
    assertThat(revised.status()).isEqualTo(201);
    assertThat(revised.data().get("capacityVersion").asInt()).isEqualTo(2);
    assertThat(revised.data().get("bedCapacity").asInt()).isEqualTo(6);
    assertThat(versions(active)).isEqualTo("1:4,2:6");
    assertThat(audit("ROOM_TYPE_CAPACITY_REVISED", active)).isEqualTo(1);

    UUID inactive = createRoomType(unique("I"), 4, 1_000_000);
    post("/api/room-types/" + inactive + "/deactivate", null);
    Response inactiveRevised = revise(inactive, 3);
    assertThat(inactiveRevised.status()).isEqualTo(201);
    assertThat(inactiveRevised.data().get("status").asText()).isEqualTo("INACTIVE");
    assertThat(versions(inactive)).isEqualTo("1:4,2:3");
  }

  @Test
  @Tag("AC-S1-F04-004-02")
  @Tag("BR-RT-18")
  void aTypeUsedNowOrByAPendingAssociationIsInUse_fixture() {
    UUID used = createRoomType(unique("Us"), 4, 1_000_000);
    room(createBuilding(unique("B"), 5), "1", unique("R"), used);
    Response current = revise(used, 6);
    assertThat(current.status()).isEqualTo(409);
    assertThat(current.errorCode()).isEqualTo("ROOM_TYPE_IN_USE");
    assertThat(versions(used)).isEqualTo("1:4");

    // Fixture, Sprint 1 guard only (S4-3): a reassignment to the type pending for next month.
    HousingFixtures.Type other = fixtures.roomType(2, TODAY);
    UUID someRoom = fixtures.room(fixtures.building(5), "1", other, TODAY);
    UUID pendingTarget = createRoomType(unique("Pe"), 4, 1_000_000);
    UUID pendingVersion =
        UUID.fromString(
            scalar(
                "SELECT id::text FROM room_type_capacity_version WHERE room_type_id = ?",
                pendingTarget));
    fixtures.association(
        someRoom, new HousingFixtures.Type(pendingTarget, pendingVersion), TODAY.plusMonths(1));
    Response pending = revise(pendingTarget, 6);
    assertThat(pending.status()).isEqualTo(409);
    assertThat(pending.errorCode()).isEqualTo("ROOM_TYPE_IN_USE");
  }

  @Test
  @Tag("AC-S1-F04-004-03")
  @Tag("BR-RT-18")
  void theSameCapacityIsANoOp() {
    UUID type = createRoomType(unique("N"), 4, 1_000_000);
    Response same = revise(type, 4);
    assertThat(same.status()).isEqualTo(200);
    assertThat(same.body().get("message").asText()).isEqualTo("No change");
    assertThat(versions(type)).isEqualTo("1:4");
    assertThat(audit("ROOM_TYPE_CAPACITY_REVISED", type)).isZero();
  }
}
