package vn.edu.hust.dmhust.modules.accommodation.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.accommodation.support.AccommodationWebIT;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** S2-F14 T028: S-1 and S-2 over HTTP (http-api.md v1, RoomLabel as corrected by record 16). */
class MeRoomAssignmentApiIT extends AccommodationWebIT {

  private Session student;

  @BeforeEach
  void setUp() throws Exception {
    student = students.approved("acc-read");
  }

  @Test
  @Tag("AC-S2-F14-008-01")
  void listIsAPageSortedByStartDateDescendingByDefault() throws Exception {
    UUID older =
        fixtures.assignment(
            fixtures.room(),
            student.accountId(),
            "CHECKED_OUT",
            LocalDate.of(2026, 1, 5),
            LocalDate.of(2026, 6, 30));
    UUID newer = fixtures.allocated(student.accountId());

    Response page = list("");
    assertThat(page.status()).isEqualTo(200);
    JsonNode data = page.data();
    assertThat(data.propertyNames())
        .containsExactlyInAnyOrder("items", "page", "size", "totalElements", "totalPages");
    assertThat(data.get("totalElements").asLong()).isEqualTo(2);
    assertThat(data.get("items").get(0).get("id").asText()).isEqualTo(newer.toString());
    assertThat(data.get("items").get(1).get("id").asText()).isEqualTo(older.toString());

    Response ascending = list("?sort=createdAt,asc");
    assertThat(ascending.status()).isEqualTo(200);
    assertThat(list("?sort=status,asc").status()).isEqualTo(400);
    assertThat(list("?sort=status,asc").errorCode()).isEqualTo("VALIDATION_FAILED");
    assertThat(list("?size=101").status()).isEqualTo(400);
  }

  @Test
  @Tag("AC-S2-F14-008-01")
  @Tag("AC-S2-F14-008-02")
  @Tag("BR-AUTH-04")
  void readReturnsTheOwnRoomAssignmentShapeAndHidesOthers() throws Exception {
    UUID own = fixtures.allocated(student.accountId());

    Response response = read(own, student);
    assertThat(response.status()).isEqualTo(200);
    JsonNode data = response.data();
    assertThat(data.propertyNames())
        .containsExactlyInAnyOrder(
            "id",
            "status",
            "room",
            "startDate",
            "expectedEndDate",
            "upcoming",
            "checkedInAt",
            "checkedOutAt",
            "cancelledAt",
            "cancellationRequests");
    assertThat(data.get("room").propertyNames())
        .containsExactlyInAnyOrder("roomId", "buildingId", "buildingCode", "floor", "roomNumber");
    assertThat(data.get("room").get("floor").isString()).isTrue();
    assertThat(data.get("room").get("floor").asText()).isEqualTo("3");
    assertThat(data.get("startDate").asText()).isEqualTo("2027-01-10");
    assertThat(data.get("upcoming").asBoolean()).isTrue();

    UUID theirs = fixtures.allocated(students.approved("acc-read-other").accountId());
    Response foreign = read(theirs, student);
    Response missing = read(UUID.randomUUID(), student);
    assertThat(foreign.status()).isEqualTo(404);
    assertThat(foreign.body()).isEqualTo(missing.body());
  }

  /** The 401/403 part of AC 009-01 stays blocked (OPEN-04), so no AC tag here. */
  @Test
  void refusals() throws Exception {
    assertThat(call(HttpMethod.GET, "/api/me/room-assignments", null, null).status())
        .isEqualTo(401);
    Response staff =
        call(
            HttpMethod.GET,
            "/api/me/room-assignments",
            students.staff(RoleCode.ACCOMMODATION_STAFF),
            null);
    assertThat(staff.status()).isEqualTo(403);
    assertThat(staff.errorCode()).isEqualTo("FORBIDDEN");
    Response pending =
        call(HttpMethod.GET, "/api/me/room-assignments", students.pending("acc-read-p"), null);
    assertThat(pending.status()).isEqualTo(403);
    assertThat(pending.errorCode()).isEqualTo("PROFILE_NOT_APPROVED");
  }

  private Response list(String query) throws Exception {
    return call(HttpMethod.GET, "/api/me/room-assignments" + query, student, null);
  }

  private Response read(UUID id, Session session) throws Exception {
    return call(HttpMethod.GET, "/api/me/room-assignments/" + id, session, null);
  }
}
