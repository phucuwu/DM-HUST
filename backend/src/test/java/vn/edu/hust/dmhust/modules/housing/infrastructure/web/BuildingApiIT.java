package vn.edu.hust.dmhust.modules.housing.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.BuildingRepository;
import vn.edu.hust.dmhust.modules.housing.support.HousingWebIT;

/** T026: the building routes of contracts/housing-api.md §Buildings, as a Housing Manager. */
class BuildingApiIT extends HousingWebIT {

  @Autowired BuildingRepository buildings;

  private Response create(String code, String address, Object floorCount) {
    return post(
        "/api/buildings",
        "{\"code\":"
            + (code == null ? "null" : "\"" + code + "\"")
            + ",\"address\":"
            + (address == null ? "null" : "\"" + address + "\"")
            + ",\"floorCount\":"
            + floorCount
            + "}");
  }

  private long buildingsWithCode(String code) {
    return count("SELECT count(*) FROM building WHERE lower(code) = lower(?)", code);
  }

  @Test
  @Tag("AC-S1-F04-001-01")
  void createGives201ActiveAndOneAuditRowAndDuplicatesOrBadValuesAreRefused() {
    String code = unique("B");
    Response created = create(code, "1 Dai Co Viet", 5);

    assertThat(created.status()).isEqualTo(201);
    assertThat(created.data().get("status").asText()).isEqualTo("ACTIVE");
    assertThat(created.data().get("code").asText()).isEqualTo(code);
    assertThat(created.data().get("floorCount").asInt()).isEqualTo(5);
    assertThat(audit("BUILDING_CREATED", created.id())).isEqualTo(1);

    Response duplicate = create(code.toLowerCase(), "Elsewhere", 3);
    assertThat(duplicate.status()).isEqualTo(409);
    assertThat(duplicate.errorCode()).isEqualTo("BUILDING_CODE_TAKEN");

    String other = unique("B");
    Response noAddress = post("/api/buildings", "{\"code\":\"" + other + "\",\"floorCount\":5}");
    assertThat(noAddress.status()).isEqualTo(400);
    assertThat(noAddress.detailFields()).contains("address");
    Response zeroFloors = create(other, "1 Dai Co Viet", 0);
    assertThat(zeroFloors.status()).isEqualTo(400);
    assertThat(zeroFloors.detailFields()).contains("floorCount");
    assertThat(buildingsWithCode(other)).isZero();
  }

  @Test
  @Tag("AC-S1-F04-001-02")
  void theFloorCountCannotDropBelowTheHighestUsedFloor() {
    UUID building = createBuilding(unique("B"), 12);
    var type = fixtures.roomType(2, TODAY);
    fixtures.room(building, "9", type, TODAY);
    fixtures.room(building, "10", type, TODAY);
    long version = count("SELECT version FROM building WHERE id = ?", building);

    Response below =
        patch("/api/buildings/" + building, "{\"version\":" + version + ",\"floorCount\":9}");
    assertThat(below.status()).isEqualTo(409);
    assertThat(below.errorCode()).isEqualTo("FLOOR_COUNT_BELOW_USED_FLOOR");
    assertThat(count("SELECT floor_count FROM building WHERE id = ?", building)).isEqualTo(12);

    Response equal =
        patch("/api/buildings/" + building, "{\"version\":" + version + ",\"floorCount\":10}");
    assertThat(equal.status()).isEqualTo(200);
    assertThat(equal.data().get("floorCount").asInt()).isEqualTo(10);
    assertThat(audit("BUILDING_UPDATED", building)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S1-F04-001-03")
  void deactivationNeedsInactiveRoomsAndReactivationLeavesThemInactive() {
    UUID building = createBuilding(unique("B"), 5);
    UUID type = createRoomType(unique("T"), 2, 500_000);
    UUID room = room(building, "1", unique("R"), type);

    Response refused = post("/api/buildings/" + building + "/deactivate", null);
    assertThat(refused.status()).isEqualTo(409);
    assertThat(refused.errorCode()).isEqualTo("BUILDING_HAS_ACTIVE_ROOMS");

    assertThat(roomStatus(room, "INACTIVE").status()).isEqualTo(200);
    Response deactivated = post("/api/buildings/" + building + "/deactivate", null);
    assertThat(deactivated.status()).isEqualTo(200);
    assertThat(deactivated.data().get("status").asText()).isEqualTo("INACTIVE");
    assertThat(audit("BUILDING_DEACTIVATED", building)).isEqualTo(1);

    Response reactivated = post("/api/buildings/" + building + "/reactivate", null);
    assertThat(reactivated.status()).isEqualTo(200);
    assertThat(reactivated.data().get("status").asText()).isEqualTo("ACTIVE");
    assertThat(scalar("SELECT status FROM room WHERE id = ?", room)).isEqualTo("INACTIVE");
    assertThat(audit("BUILDING_REACTIVATED", building)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S1-F04-001-04")
  void deleteIsSoftAndFinalAndRefusedForABuildingWithRooms() {
    String code = unique("B");
    UUID building = createBuilding(code, 5);

    Response deleted = asManager(HttpMethod.DELETE, "/api/buildings/" + building, null);
    assertThat(deleted.status()).isEqualTo(204);
    assertThat(buildings.findById(building)).isEmpty();
    assertThat(scalar("SELECT is_deleted::text FROM building WHERE id = ?", building))
        .isEqualTo("true");
    assertThat(audit("BUILDING_DELETED", building)).isEqualTo(1);
    // The code is free again, and no route restores the deleted building.
    assertThat(createBuilding(code, 3)).isNotEqualTo(building);
    assertThat(post("/api/buildings/" + building + "/reactivate", null).status()).isEqualTo(404);
    assertThat(asManager(HttpMethod.DELETE, "/api/buildings/" + building, null).status())
        .isEqualTo(404);

    UUID withRoom = createBuilding(unique("B"), 5);
    fixtures.room(withRoom, "1", fixtures.roomType(2, TODAY), TODAY);
    Response refused = asManager(HttpMethod.DELETE, "/api/buildings/" + withRoom, null);
    assertThat(refused.status()).isEqualTo(409);
    assertThat(refused.errorCode()).isEqualTo("BUILDING_HAS_ROOMS");
    assertThat(buildings.findById(withRoom)).isPresent();
  }

  @Test
  @Tag("AC-S1-F04-001-08")
  void aStaleVersionConflictsOmittedFieldsStayAndNullRequiredFieldsAreRefused() {
    String code = unique("B");
    UUID building = createBuilding(code, 5);
    long version = count("SELECT version FROM building WHERE id = ?", building);

    Response renamed =
        patch(
            "/api/buildings/" + building,
            "{\"version\":" + version + ",\"address\":\"2 Ta Quang Buu\"}");
    assertThat(renamed.status()).isEqualTo(200);
    assertThat(renamed.data().get("code").asText()).isEqualTo(code);
    assertThat(renamed.data().get("floorCount").asInt()).isEqualTo(5);
    assertThat(renamed.data().get("address").asText()).isEqualTo("2 Ta Quang Buu");
    assertThat(renamed.version()).isGreaterThan(version);

    Response stale =
        patch("/api/buildings/" + building, "{\"version\":" + version + ",\"floorCount\":7}");
    assertThat(stale.status()).isEqualTo(409);
    assertThat(stale.errorCode()).isEqualTo("VERSION_CONFLICT");

    for (String field : new String[] {"code", "address", "floorCount"}) {
      Response nulled =
          patch(
              "/api/buildings/" + building,
              "{\"version\":" + renamed.version() + ",\"" + field + "\":null}");
      assertThat(nulled.status()).as(field).isEqualTo(400);
      assertThat(nulled.detailFields()).as(field).contains(field);
    }
    assertThat(scalar("SELECT address FROM building WHERE id = ?", building))
        .isEqualTo("2 Ta Quang Buu");
    assertThat(count("SELECT floor_count FROM building WHERE id = ?", building)).isEqualTo(5);

    Response noOp =
        patch(
            "/api/buildings/" + building,
            "{\"version\":" + renamed.version() + ",\"floorCount\":5}");
    assertThat(noOp.status()).isEqualTo(200);
    assertThat(noOp.body().get("message").asText()).isEqualTo("No change");
    assertThat(audit("BUILDING_UPDATED", building)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S1-F04-001-07")
  void codeAndAddressLengthsAreCheckedAfterTrimming() {
    String code20 = unique("L").substring(0, 1) + unique("C").substring(1, 20);
    assertThat(create(code20, "a".repeat(500), 3).status()).isEqualTo(201);

    String code21 = code20 + "x";
    Response tooLong = create(code21, "addr", 3);
    assertThat(tooLong.status()).isEqualTo(400);
    assertThat(tooLong.detailFields()).contains("code");
    Response addressTooLong = create(unique("B"), "a".repeat(501), 3);
    assertThat(addressTooLong.status()).isEqualTo(400);
    assertThat(addressTooLong.detailFields()).contains("address");

    String code = unique("B");
    createBuilding(code, 3);
    Response padded = create("  " + code.toLowerCase() + " ", "addr", 3);
    assertThat(padded.status()).isEqualTo(409);
    assertThat(padded.errorCode()).isEqualTo("BUILDING_CODE_TAKEN");
    assertThat(create("  " + unique("P") + "  ", "addr", 3).data().get("code").asText())
        .doesNotStartWith(" ")
        .doesNotEndWith(" ");
  }
}
