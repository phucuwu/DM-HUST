package vn.edu.hust.dmhust.modules.housing.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals.*;

import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.housing.support.HousingWebIT;

class HousingDirectoryIT extends HousingWebIT {
  @Test
  void buildingsExposeVersionAndHideDeletedRecords() {
    var id = createBuilding(unique("B"), 3);
    var detail = asManager(GET, "/api/buildings/" + id, null);
    assertThat(detail.status()).isEqualTo(200);
    assertThat(detail.data().get("version").asLong()).isZero();
    asManager(org.springframework.http.HttpMethod.DELETE, "/api/buildings/" + id, null);
    assertThat(asManager(GET, "/api/buildings/" + id, null).status()).isEqualTo(404);
    var page = asManager(GET, "/api/buildings?size=100", null);
    assertThat(page.status()).isEqualTo(200);
    assertThat(page.data().get("items").toString()).doesNotContain(id.toString());
  }

  @Test
  void roomFiltersPaginationAndRentRedaction() {
    var building = createBuilding(unique("B"), 3);
    var type = createRoomType(unique("T"), 4, 500000);
    var room = room(building, "2", "201", type);
    var path = "/api/rooms?buildingId=" + building + "&floor=2&status=AVAILABLE&size=1";
    var page = asManager(GET, path, null);
    assertThat(page.status()).isEqualTo(200);
    assertThat(page.data().get("totalElements").asLong()).isEqualTo(1);
    assertThat(page.data().get("items").get(0).get("id").asText()).isEqualTo(room.toString());
    assertThat(page.data().get("items").get(0).get("monthlyRent").asLong()).isEqualTo(500000);
    var hidden = call(GET, path, null, MAINTENANCE_STAFF.auth());
    assertThat(hidden.status()).isEqualTo(200);
    assertThat(hidden.data().get("items").get(0).has("monthlyRent")).isFalse();
    assertThat(
            call(GET, "/api/rooms/" + room, null, MAINTENANCE_STAFF.auth())
                .data()
                .has("monthlyRent"))
        .isFalse();
    var beyond = asManager(GET, path + "&page=1", null);
    assertThat(beyond.data().get("items").isEmpty()).isTrue();
    assertThat(beyond.data().get("totalElements").asLong()).isEqualTo(1);
    assertThat(
            asManager(GET, "/api/rooms?buildingId=" + building + "&floor=1", null)
                .data()
                .get("items")
                .isEmpty())
        .isTrue();
  }

  @Test
  void currentRentIgnoresFuturePricesAndTypeStatusFilters() {
    var type = createRoomType(unique("T"), 4, 500000);
    jdbc.update(
        "INSERT INTO room_type_rent_price(id,room_type_id,monthly_rent,effective_from,created_at) VALUES (?,?,?,?,now())",
        UUID.randomUUID(),
        type,
        900000,
        TODAY.plusDays(1));
    var detail = asManager(GET, "/api/room-types/" + type, null);
    assertThat(detail.status()).isEqualTo(200);
    assertThat(detail.data().get("monthlyRent").asLong()).isEqualTo(500000);
    assertThat(detail.data().get("capacityVersion").asInt()).isEqualTo(1);
    post("/api/room-types/" + type + "/deactivate", null);
    assertThat(
            asManager(GET, "/api/room-types?status=INACTIVE&size=100", null)
                .data()
                .get("items")
                .toString())
        .contains(type.toString());
    assertThat(
            asManager(GET, "/api/room-types?status=ACTIVE&size=100", null)
                .data()
                .get("items")
                .toString())
        .doesNotContain(type.toString());
  }

  @Test
  @Tag("AC-S1-F05-002-01")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void readGrantsAndInvalidInputs() {
    for (var route : List.of("/api/buildings", "/api/room-types", "/api/rooms")) {
      for (var principal : List.of(HOUSING_MANAGER, ACCOMMODATION_STAFF, FINANCE_STAFF))
        assertThat(call(GET, route, null, principal.auth()).status()).isEqualTo(200);
      for (var principal : List.of(SYSTEM_ADMINISTRATOR, STUDENT)) {
        assertThat(call(GET, route, null, principal.auth()).status()).isEqualTo(403);
        assertThat(call(GET, route + "/" + UUID.randomUUID(), null, principal.auth()).status())
            .isEqualTo(403);
      }
      assertThat(call(GET, route, null, null).status()).isEqualTo(401);
      assertThat(asManager(GET, route + "?status=BAD", null).status()).isEqualTo(400);
      assertThat(asManager(GET, route + "?size=101", null).status()).isEqualTo(400);
      assertThat(asManager(GET, route + "?page=-1", null).status()).isEqualTo(400);
      assertThat(asManager(GET, route + "?sort=name,asc", null).status()).isEqualTo(400);
      assertThat(asManager(GET, route + "/" + UUID.randomUUID(), null).status()).isEqualTo(404);
    }
    assertThat(call(GET, "/api/room-types", null, MAINTENANCE_STAFF.auth()).status())
        .isEqualTo(403);
    assertThat(asManager(GET, "/api/rooms?floor=bad", null).status()).isEqualTo(400);
    assertThat(asManager(GET, "/api/rooms?buildingId=bad", null).status()).isEqualTo(400);
  }
}
