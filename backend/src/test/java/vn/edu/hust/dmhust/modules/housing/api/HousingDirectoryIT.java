package vn.edu.hust.dmhust.modules.housing.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals.*;

import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.housing.support.HousingWebIT;

class HousingDirectoryIT extends HousingWebIT {
  @org.springframework.beans.factory.annotation.Autowired
  vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler signIn;

  @org.springframework.beans.factory.annotation.Autowired
  vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec codec;

  private final java.util.Map<String, vn.edu.hust.dmhust.support.TestSessions.Session> sessions =
      new java.util.HashMap<>();

  private Response read(
      String path,
      vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals.Principal principal) {
    if (principal == null) return call(GET, path, null, null);
    var session =
        sessions.computeIfAbsent(
            principal.label(),
            key -> {
              var factory = new vn.edu.hust.dmhust.support.TestSessions(jdbc, signIn, codec);
              return principal == STUDENT
                  ? factory.student("directory")
                  : factory.staff(
                      "directory",
                      principal.roles().stream()
                          .map(vn.edu.hust.dmhust.modules.identity.domain.RoleCode::valueOf)
                          .toArray(vn.edu.hust.dmhust.modules.identity.domain.RoleCode[]::new));
            });
    return call(
        GET,
        path,
        null,
        request -> {
          request.setCookies(session.cookie());
          return request;
        });
  }

  @Test
  void buildingsExposeVersionAndHideDeletedRecords() {
    var id = createBuilding(unique("B"), 3);
    var detail = read("/api/buildings/" + id, HOUSING_MANAGER);
    assertThat(detail.status()).isEqualTo(200);
    assertThat(detail.data().get("version").asLong()).isZero();
    asManager(org.springframework.http.HttpMethod.DELETE, "/api/buildings/" + id, null);
    assertThat(read("/api/buildings/" + id, HOUSING_MANAGER).status()).isEqualTo(404);
    var page = read("/api/buildings?size=100", HOUSING_MANAGER);
    assertThat(page.status()).isEqualTo(200);
    assertThat(page.data().get("items").toString()).doesNotContain(id.toString());
  }

  @Test
  void roomTotalCountsEachVisibleRoomOnceEvenWithoutCurrentRent() {
    var building = createBuilding(unique("B"), 3);
    var type = createRoomType(unique("T"), 4, 500000);
    var visible = room(building, "2", "201", type);
    var future = room(building, "2", "202", type);
    jdbc.update(
        "INSERT INTO room_type_association(id,room_id,room_type_id,capacity_version_id,effective_from,created_at)"
            + " SELECT gen_random_uuid(),room_id,room_type_id,capacity_version_id,effective_from-1,now()"
            + " FROM room_type_association WHERE room_id=?",
        visible);
    jdbc.update(
        "UPDATE room_type_association SET effective_from=effective_from+30 WHERE room_id=?",
        future);
    jdbc.update(
        "UPDATE room_type_rent_price SET effective_from=effective_from+30 WHERE room_type_id=?",
        type);

    var path = "/api/rooms?buildingId=" + building;
    var page = read(path, HOUSING_MANAGER).data();
    assertThat(page.get("items").size()).isEqualTo(1);
    assertThat(page.get("items").get(0).get("id").asText()).isEqualTo(visible.toString());
    assertThat(page.get("totalElements").asLong()).isEqualTo(1);

    jdbc.update("UPDATE building SET is_deleted=true,deleted_at=now() WHERE id=?", building);
    var deleted = read(path, HOUSING_MANAGER).data();
    assertThat(deleted.get("items").size()).isZero();
    assertThat(deleted.get("totalElements").asLong()).isZero();
  }

  @Test
  void roomFiltersPaginationAndRentRedaction() {
    var building = createBuilding(unique("B"), 3);
    var type = createRoomType(unique("T"), 4, 500000);
    var room = room(building, "2", "201", type);
    var path = "/api/rooms?buildingId=" + building + "&floor=2&status=AVAILABLE&size=1";
    var page = read(path, HOUSING_MANAGER);
    assertThat(page.status()).isEqualTo(200);
    assertThat(page.data().get("totalElements").asLong()).isEqualTo(1);
    assertThat(page.data().get("items").get(0).get("id").asText()).isEqualTo(room.toString());
    assertThat(page.data().get("items").get(0).get("monthlyRent").asLong()).isEqualTo(500000);
    var hidden = read(path, MAINTENANCE_STAFF);
    assertThat(hidden.status()).isEqualTo(200);
    assertThat(hidden.data().get("totalElements").asLong()).isEqualTo(1);
    assertThat(hidden.data().get("items").get(0).has("monthlyRent")).isFalse();
    assertThat(read("/api/rooms/" + room, MAINTENANCE_STAFF).data().has("monthlyRent")).isFalse();
    var beyond = read(path + "&page=1", HOUSING_MANAGER);
    assertThat(beyond.data().get("items").isEmpty()).isTrue();
    assertThat(beyond.data().get("totalElements").asLong()).isEqualTo(1);
    assertThat(
            read("/api/rooms?buildingId=" + building + "&floor=1", HOUSING_MANAGER)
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
    var detail = read("/api/room-types/" + type, HOUSING_MANAGER);
    assertThat(detail.status()).isEqualTo(200);
    assertThat(detail.data().get("monthlyRent").asLong()).isEqualTo(500000);
    assertThat(detail.data().get("capacityVersion").asInt()).isEqualTo(1);
    post("/api/room-types/" + type + "/deactivate", null);
    assertThat(
            read("/api/room-types?status=INACTIVE&size=100", HOUSING_MANAGER)
                .data()
                .get("items")
                .toString())
        .contains(type.toString());
    assertThat(
            read("/api/room-types?status=ACTIVE&size=100", HOUSING_MANAGER)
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
        assertThat(read(route, principal).status()).isEqualTo(200);
      for (var principal : List.of(SYSTEM_ADMINISTRATOR, STUDENT)) {
        assertThat(read(route, principal).status()).isEqualTo(403);
        assertThat(read(route + "/" + UUID.randomUUID(), principal).status()).isEqualTo(403);
      }
      assertThat(read(route, null).status()).isEqualTo(401);
      assertThat(read(route + "?status=BAD", HOUSING_MANAGER).status()).isEqualTo(400);
      assertThat(read(route + "?size=101", HOUSING_MANAGER).status()).isEqualTo(400);
      assertThat(read(route + "?page=-1", HOUSING_MANAGER).status()).isEqualTo(400);
      assertThat(read(route + "?sort=name,asc", HOUSING_MANAGER).status()).isEqualTo(400);
      assertThat(read(route + "/" + UUID.randomUUID(), HOUSING_MANAGER).status()).isEqualTo(404);
    }
    assertThat(read("/api/room-types", MAINTENANCE_STAFF).status()).isEqualTo(403);
    assertThat(read("/api/rooms?floor=bad", HOUSING_MANAGER).status()).isEqualTo(400);
    assertThat(read("/api/rooms?buildingId=bad", HOUSING_MANAGER).status()).isEqualTo(400);
  }
}
