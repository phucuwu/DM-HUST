package vn.edu.hust.dmhust.modules.housing.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.housing.support.HousingWebIT;

/** T053: PATCH /api/room-types/{roomTypeId}, name and description only (PR-RT-03). */
class EditRoomTypeApiIT extends HousingWebIT {

  private long version(UUID type) {
    return count("SELECT version FROM room_type WHERE id = ?", type);
  }

  private long history(UUID type) {
    return count(
        "SELECT (SELECT count(*) FROM room_type_capacity_version WHERE room_type_id = ?)"
            + " + (SELECT count(*) FROM room_type_rent_price WHERE room_type_id = ?)",
        type,
        type);
  }

  @Test
  @Tag("AC-S1-F04-003-01")
  @Tag("BR-RT-10")
  @Tag("BR-RT-25")
  @Tag("BR-RT-28")
  @Tag("BR-RT-31")
  void nameAndDescriptionChangeOnActiveAndInactiveTypesWithoutTouchingHistory() {
    UUID active = createRoomType(unique("A"), 4, 1_000_000);
    UUID inactive = createRoomType(unique("I"), 2, 500_000);
    post("/api/room-types/" + inactive + "/deactivate", null);

    for (UUID type : new UUID[] {active, inactive}) {
      long before = history(type);
      String name = unique("E");
      Response edited =
          patch(
              "/api/room-types/" + type,
              "{\"version\":"
                  + version(type)
                  + ",\"name\":\""
                  + name
                  + "\","
                  + "\"description\":\"Quiet floor\"}");
      assertThat(edited.status()).isEqualTo(200);
      assertThat(edited.data().get("name").asText()).isEqualTo(name);
      assertThat(edited.data().get("description").asText()).isEqualTo("Quiet floor");
      assertThat(history(type)).isEqualTo(before);
      assertThat(audit("ROOM_TYPE_UPDATED", type)).isEqualTo(1);
      assertThat(
              scalar(
                  "SELECT new_values->>'name' FROM audit_event"
                      + " WHERE event_type = 'ROOM_TYPE_UPDATED' AND target_id = ?",
                  type.toString()))
          .isEqualTo(name);
    }
    assertThat(scalar("SELECT status FROM room_type WHERE id = ?", inactive)).isEqualTo("INACTIVE");

    String taken = unique("Tk");
    createRoomType(taken, 1, 1);
    Response duplicate =
        patch(
            "/api/room-types/" + active,
            "{\"version\":" + version(active) + ",\"name\":\"" + taken.toLowerCase() + "\"}");
    assertThat(duplicate.status()).isEqualTo(409);
    assertThat(duplicate.errorCode()).isEqualTo("ROOM_TYPE_NAME_TAKEN");
  }

  @Test
  @Tag("AC-S1-F04-003-02")
  @Tag("BR-RT-28")
  void capacityAndRentAreNotEditableHereAndTheMessageNamesTheirOperations() {
    UUID type = createRoomType(unique("C"), 4, 1_000_000);
    for (String field : new String[] {"bedCapacity", "monthlyRent"}) {
      Response refused =
          patch(
              "/api/room-types/" + type, "{\"version\":" + version(type) + ",\"" + field + "\":6}");
      assertThat(refused.status()).isEqualTo(400);
      assertThat(refused.detailFields()).containsExactly(field);
      assertThat(refused.detailCodes()).containsExactly("FIELD_NOT_EDITABLE");
      assertThat(refused.body().toString()).contains("capacity-versions", "rent scheduling");
    }
    assertThat(
            count("SELECT count(*) FROM room_type_capacity_version WHERE room_type_id = ?", type))
        .isEqualTo(1);
    assertThat(audit("ROOM_TYPE_UPDATED", type)).isZero();
  }

  @Test
  @Tag("AC-S1-F04-003-04")
  void staleVersionOmittedFieldsAndExplicitNulls() {
    String name = unique("V");
    UUID type = createRoomType(name, 4, 1_000_000);
    long v0 = version(type);
    Response described =
        patch("/api/room-types/" + type, "{\"version\":" + v0 + ",\"description\":\"Old\"}");
    assertThat(described.status()).isEqualTo(200);
    assertThat(described.data().get("name").asText()).isEqualTo(name);

    Response stale =
        patch(
            "/api/room-types/" + type, "{\"version\":" + v0 + ",\"name\":\"" + unique("S") + "\"}");
    assertThat(stale.status()).isEqualTo(409);
    assertThat(stale.errorCode()).isEqualTo("VERSION_CONFLICT");

    Response nullName =
        patch("/api/room-types/" + type, "{\"version\":" + described.version() + ",\"name\":null}");
    assertThat(nullName.status()).isEqualTo(400);
    assertThat(nullName.detailFields()).contains("name");

    Response cleared =
        patch(
            "/api/room-types/" + type,
            "{\"version\":" + described.version() + ",\"description\":null}");
    assertThat(cleared.status()).isEqualTo(200);
    assertThat(cleared.data().get("description").isNull()).isTrue();
    assertThat(cleared.data().get("name").asText()).isEqualTo(name);
    assertThat(scalar("SELECT description FROM room_type WHERE id = ?", type)).isNull();
  }

  @Test
  @Tag("AC-S1-F04-003-04")
  void theNameIsTrimmedAndAtMost200CharactersOnEdit() {
    UUID type = createRoomType(unique("L"), 1, 1);
    Response tooLong =
        patch(
            "/api/room-types/" + type,
            "{\"version\":" + version(type) + ",\"name\":\"" + "n".repeat(201) + "\"}");
    assertThat(tooLong.status()).isEqualTo(400);
    assertThat(tooLong.detailFields()).contains("name");
  }
}
