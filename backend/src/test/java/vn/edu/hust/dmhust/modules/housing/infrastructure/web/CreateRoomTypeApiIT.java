package vn.edu.hust.dmhust.modules.housing.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.housing.support.HousingWebIT;

/** T032: POST /api/room-types (contracts/housing-api.md §Room types). */
class CreateRoomTypeApiIT extends HousingWebIT {

  private Response create(String name, Object capacity, Object rent) {
    return post(
        "/api/room-types",
        "{\"name\":"
            + (name == null ? "null" : "\"" + name + "\"")
            + ",\"bedCapacity\":"
            + capacity
            + ",\"monthlyRent\":"
            + rent
            + "}");
  }

  private long typesNamed(String name) {
    return count("SELECT count(*) FROM room_type WHERE lower(name) = lower(?)", name);
  }

  @Test
  @Tag("AC-S1-F04-002-01")
  @Tag("BR-RT-02")
  @Tag("BR-RT-05")
  @Tag("BR-RT-07")
  @Tag("BR-RT-10")
  @Tag("BR-RT-11")
  @Tag("BR-RT-19")
  @Tag("BR-RT-21")
  @Tag("BR-RT-26")
  void creationStoresTheTypeVersionOneAndTheInitialRentDatedToday() {
    String name = unique("Std");
    Response created = create(name, 4, 1_000_000);

    assertThat(created.status()).isEqualTo(201);
    UUID id = created.id();
    assertThat(created.data().get("status").asText()).isEqualTo("ACTIVE");
    assertThat(created.data().get("capacityVersion").asInt()).isEqualTo(1);
    assertThat(created.data().get("bedCapacity").asInt()).isEqualTo(4);
    assertThat(created.data().get("monthlyRent").asLong()).isEqualTo(1_000_000);
    assertThat(created.data().get("rentEffectiveFrom").asText()).isEqualTo(TODAY.toString());

    assertThat(scalar("SELECT status FROM room_type WHERE id = ?", id)).isEqualTo("ACTIVE");
    assertThat(
            jdbc.queryForList(
                "SELECT version_number || ':' || bed_capacity FROM room_type_capacity_version"
                    + " WHERE room_type_id = ?",
                String.class,
                id))
        .containsExactly("1:4");
    assertThat(
            jdbc.queryForList(
                "SELECT monthly_rent || ':' || effective_from FROM room_type_rent_price"
                    + " WHERE room_type_id = ?",
                String.class,
                id))
        .containsExactly("1000000:" + TODAY);
    assertThat(audit("ROOM_TYPE_CREATED", id)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S1-F04-002-02")
  @Tag("BR-RT-25")
  void aNameIsTakenIgnoringCaseEvenByAnInactiveType() {
    String name = unique("Std");
    UUID standard = createRoomType(name, 4, 1_000_000);
    assertThat(post("/api/room-types/" + standard + "/deactivate", null).status()).isEqualTo(200);

    Response duplicate = create(name.toLowerCase(), 2, 500_000);
    assertThat(duplicate.status()).isEqualTo(409);
    assertThat(duplicate.errorCode()).isEqualTo("ROOM_TYPE_NAME_TAKEN");
    assertThat(typesNamed(name)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S1-F04-002-03")
  @Tag("BR-RT-02")
  @Tag("BR-RT-11")
  @Tag("BR-RT-26")
  void capacityAndRentMustBePositiveWholeNumbersAndTheNameIsRequired() {
    String name = unique("Bad");
    for (Object bad : List.of(0, -1, 4.5, "null")) {
      Response capacity = create(name, bad, 1_000_000);
      assertThat(capacity.status()).as("capacity " + bad).isEqualTo(400);
      assertThat(capacity.detailFields()).as("capacity " + bad).contains("bedCapacity");
      Response rent = create(name, 4, bad);
      assertThat(rent.status()).as("rent " + bad).isEqualTo(400);
      assertThat(rent.detailFields()).as("rent " + bad).contains("monthlyRent");
    }
    Response noName = create(null, 4, 1_000_000);
    assertThat(noName.status()).isEqualTo(400);
    assertThat(noName.detailFields()).contains("name");
    assertThat(create(" ", 4, 1_000_000).status()).isEqualTo(400);
    assertThat(typesNamed(name)).isZero();
  }

  @Test
  @Tag("AC-S1-F04-002-05")
  void theNameIsTrimmedAndAtMost200Characters() {
    String long200 = unique("N") + "n".repeat(180);
    Response ok = create(long200, 1, 1);
    assertThat(ok.status()).isEqualTo(201);

    Response tooLong = create(long200 + "x", 1, 1);
    assertThat(tooLong.status()).isEqualTo(400);
    assertThat(tooLong.detailFields()).contains("name");

    String name = unique("Std");
    createRoomType(name, 2, 1);
    Response padded = create("  " + name.toUpperCase() + " ", 2, 1);
    assertThat(padded.status()).isEqualTo(409);
    assertThat(padded.errorCode()).isEqualTo("ROOM_TYPE_NAME_TAKEN");
    Response trimmed = create("  " + unique("Pad") + "  ", 2, 1);
    assertThat(trimmed.data().get("name").asText()).doesNotStartWith(" ").doesNotEndWith(" ");
  }
}
