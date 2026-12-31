package vn.edu.hust.dmhust.modules.housing.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.transaction.PlatformTransactionManager;
import vn.edu.hust.dmhust.modules.housing.application.room.ManageRoomTypeChangeHandler;
import vn.edu.hust.dmhust.modules.housing.application.roomtype.ManageRentChangeHandler;
import vn.edu.hust.dmhust.modules.housing.contract.EffectiveHousingHistory;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock;
import vn.edu.hust.dmhust.modules.housing.support.FinanceObligationFixtures;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.housing.support.HousingWebIT;
import vn.edu.hust.dmhust.modules.housing.support.Race;

/** Scheduled rent and room-type changes (US-S1-F04-009) over HTTP and PostgreSQL. */
class ScheduledChangeApiIT extends HousingWebIT {

  private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final LocalDate OPENED = LocalDate.of(2026, 1, 1);
  private static final LocalDate NOV = LocalDate.of(2026, 11, 1);
  private static final LocalDate DEC = LocalDate.of(2026, 12, 1);
  private static final LocalDate JAN = LocalDate.of(2027, 1, 1);
  private static final LocalDate FEB = LocalDate.of(2027, 2, 1);
  private static final LocalDate MAR = LocalDate.of(2027, 3, 1);
  private static final LocalDate APR = LocalDate.of(2027, 4, 1);

  @Autowired PlatformTransactionManager transactions;
  @Autowired EffectiveHousingHistory history;
  @Autowired RoomCapacityLock capacities;
  @Autowired ManageRentChangeHandler rents;
  @Autowired ManageRoomTypeChangeHandler roomTypes;

  private FinanceObligationFixtures finance;
  private HousingFixtures.Type type;
  private HousingFixtures.Type target;
  private UUID room;

  @BeforeEach
  void aRoomAndAnotherType() {
    finance = new FinanceObligationFixtures(jdbc, transactions);
    type = fixtures.roomType(4, OPENED);
    target = fixtures.roomType(2, OPENED);
    room = fixtures.room(fixtures.building(5), "1", type, OPENED);
  }

  private static String rentPath(UUID id) {
    return "/api/room-types/" + id + "/rent-changes";
  }

  private static String typePath(UUID id) {
    return "/api/rooms/" + id + "/type-changes";
  }

  private Response scheduleRent(long rent, LocalDate date) {
    return post(
        rentPath(type.id()), "{\"monthlyRent\":%d,\"effectiveFrom\":\"%s\"}".formatted(rent, date));
  }

  private Response scheduleType(UUID roomType, LocalDate date) {
    return post(
        typePath(room),
        "{\"roomTypeId\":\"%s\",\"effectiveFrom\":\"%s\"}".formatted(roomType, date));
  }

  private Response read(String path) {
    return asManager(HttpMethod.GET, path, null);
  }

  private long currentRent() {
    return jdbc.queryForObject(
        "SELECT monthly_rent FROM room_type_rent_price WHERE room_type_id = ?",
        Long.class,
        type.id());
  }

  private List<Map<String, Object>> rentRows() {
    return jdbc.queryForList(
        "SELECT monthly_rent, effective_from::text AS day FROM room_type_rent_price"
            + " WHERE room_type_id = ? ORDER BY effective_from",
        type.id());
  }

  private List<Map<String, Object>> typeRows() {
    return jdbc.queryForList(
        "SELECT room_type_id, capacity_version_id, effective_from::text AS day"
            + " FROM room_type_association WHERE room_id = ? ORDER BY effective_from",
        room);
  }

  private static Instant start(LocalDate day) {
    return day.atStartOfDay(VN).toInstant();
  }

  private static List<String> statuses(Response response) {
    return response.data().get("entries").valueStream().map(e -> e.get("status").asText()).toList();
  }

  @Test
  @Tag("AC-S1-F04-009-01")
  @Tag("BR-RT-04")
  @Tag("BR-RT-06")
  @Tag("BR-RT-14")
  @Tag("BR-RT-17")
  @Tag("BR-RT-33")
  void aRentChangeStartsOnTheFirstDayOfTheNextMonthForEveryRoomOfTheType() {
    long before = currentRent();
    UUID second = fixtures.room(fixtures.building(5), "2", type, OPENED);
    Response shown = read(rentPath(type.id()));
    assertThat(shown.status()).isEqualTo(200);
    assertThat(shown.data().get("nextEffectiveFrom").asText()).isEqualTo("2026-12-01");
    assertThat(shown.data().get("latestBilledMonth").isNull()).isTrue();
    assertThat(statuses(shown)).containsExactly("CURRENT");

    Response scheduled = scheduleRent(before + 1000, DEC);

    assertThat(scheduled.status()).as("%s", scheduled.body()).isEqualTo(201);
    assertThat(statuses(scheduled)).containsExactly("CURRENT", "PENDING");
    assertThat(scheduled.data().get("nextEffectiveFrom").isNull()).isTrue();
    assertThat(rentRows())
        .containsExactly(
            Map.of("monthly_rent", before, "day", "2026-01-01"),
            Map.of("monthly_rent", before + 1000, "day", "2026-12-01"));
    assertThat(audit("ROOM_TYPE_RENT_SCHEDULED", type.id())).isEqualTo(1);
    // The current rent does not change before the date.
    assertThat(read("/api/room-types/" + type.id()).data().get("monthlyRent").asLong())
        .isEqualTo(before);
    // Billing reads the scheduled rent for December, before it is in force, in both rooms.
    var billed = history.read(Set.of(room, second), start(NOV), start(JAN), Map.of());
    assertThat(billed.segments())
        .filteredOn(s -> !s.from().isBefore(start(DEC)))
        .hasSize(2)
        .allSatisfy(s -> assertThat(s.monthlyRentVnd()).isEqualTo(before + 1000));
    assertThat(billed.segments())
        .filteredOn(s -> s.from().isBefore(start(DEC)))
        .hasSize(2)
        .allSatisfy(s -> assertThat(s.monthlyRentVnd()).isEqualTo(before));
  }

  @Test
  @Tag("AC-S1-F04-009-01")
  @Tag("BR-RT-20")
  @Tag("BR-RT-24")
  void anInactiveTypeTakesNoNewRentButKeepsAScheduledOne() {
    long before = currentRent();
    assertThat(scheduleRent(before + 1000, DEC).status()).isEqualTo(201);
    assertThat(post("/api/room-types/" + type.id() + "/deactivate", null).status()).isEqualTo(200);
    assertThat(rentRows()).hasSize(2);
    assertThat(history.read(Set.of(room), start(DEC), start(JAN), Map.of()).segments())
        .singleElement()
        .satisfies(s -> assertThat(s.monthlyRentVnd()).isEqualTo(before + 1000));

    type = target;
    assertThat(post("/api/room-types/" + type.id() + "/deactivate", null).status()).isEqualTo(200);
    Response refused = scheduleRent(currentRent() + 1, DEC);
    assertThat(refused.status()).isEqualTo(409);
    assertThat(refused.errorCode()).isEqualTo("ROOM_TYPE_INACTIVE");
    assertThat(rentRows()).hasSize(1);
  }

  @Test
  @Tag("AC-S1-F04-009-01")
  @Tag("AC-S1-F04-009-04")
  @Tag("BR-RT-03")
  @Tag("BR-RT-15")
  @Tag("BR-RT-16")
  @Tag("BR-RT-32")
  void aRentChangeWaitsUntilAfterTheLatestBilledMonthAcrossAGap() {
    // January is billed and paid, March is billed and unpaid, February is not billed.
    UUID student = fixtures.student();
    UUID january = finance.issue(student, JAN, room, type.id());
    finance.pay(student, january);
    finance.issue(fixtures.student(), MAR, room, type.id());
    var ledger = finance.counts();
    long rent = currentRent() + 1000;

    Response shown = read(rentPath(type.id()));
    assertThat(shown.data().get("nextEffectiveFrom").asText()).isEqualTo("2027-04-01");
    assertThat(shown.data().get("latestBilledMonth").asText()).isEqualTo("2027-03");
    for (LocalDate early : List.of(DEC, JAN, FEB, MAR)) {
      Response refused = scheduleRent(rent, early);
      assertThat(refused.status()).as("%s", early).isEqualTo(409);
      assertThat(refused.errorCode()).isEqualTo("EFFECTIVE_DATE_CHANGED");
    }
    assertThat(rentRows()).hasSize(1);

    assertThat(scheduleRent(rent, APR).status()).isEqualTo(201);
    assertThat(rentRows().getLast()).containsEntry("day", "2027-04-01");
    assertThat(finance.counts()).as("the issued invoices are untouched").isEqualTo(ledger);
  }

  @Test
  @Tag("AC-S1-F04-009-07")
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-17")
  void aPendingRentChangeRefusesEveryOtherAndCannotBeUndone() {
    long current = currentRent();
    assertThat(scheduleRent(current, DEC).status())
        .as("the current rent: no change")
        .isEqualTo(200);
    assertThat(rentRows()).hasSize(1);
    assertThat(audit("ROOM_TYPE_RENT_SCHEDULED", type.id())).isZero();
    assertThat(scheduleRent(current + 1000, DEC).status()).isEqualTo(201);

    for (long rent : List.of(current + 2000, current + 1000, current)) {
      Response refused = scheduleRent(rent, JAN);
      assertThat(refused.status()).isEqualTo(409);
      assertThat(refused.errorCode()).isEqualTo("RENT_CHANGE_PENDING");
    }
    for (HttpMethod method : List.of(HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE)) {
      assertThat(asManager(method, rentPath(type.id()), "{}").status()).isEqualTo(405);
    }
    assertThat(rentRows()).hasSize(2);
  }

  @ParameterizedTest
  @ValueSource(strings = {"0", "-5", "1.5", "null", "\"x\""})
  @Tag("AC-S1-F04-009-01")
  void aRentMustBeAPositiveWholeNumber(String rent) {
    Response refused =
        post(
            rentPath(type.id()), "{\"monthlyRent\":" + rent + ",\"effectiveFrom\":\"2026-12-01\"}");
    assertThat(refused.status()).isEqualTo(400);
    assertThat(rentRows()).hasSize(1);
  }

  @Test
  @Tag("AC-S1-F04-009-07")
  @Tag("BR-RT-17")
  @Tag("BR-RM-54")
  void racingRequestsScheduleOneChange() {
    long rent = currentRent();
    Race.run(
        () -> rents.schedule(type.id(), rent + 1, DEC),
        () -> rents.schedule(type.id(), rent + 2, DEC));
    assertThat(rentRows()).hasSize(2);

    HousingFixtures.Type other = fixtures.roomType(3, OPENED);
    Race.run(
        () -> roomTypes.schedule(room, target.id(), DEC),
        () -> roomTypes.schedule(room, other.id(), DEC));
    assertThat(typeRows()).hasSize(2);
  }

  @Test
  @Tag("AC-S1-F04-009-02")
  @Tag("AC-S1-F04-009-06")
  @Tag("BR-RM-45")
  @Tag("BR-RM-46")
  @Tag("BR-RM-47")
  @Tag("BR-RM-56")
  @Tag("BR-RT-19")
  void aRoomTakesTheLatestVersionOfItsNewTypeFromTheDateOnAndKeepsItsHistory() {
    assertThat(
            post("/api/room-types/" + target.id() + "/capacity-versions", "{\"bedCapacity\":3}")
                .status())
        .isEqualTo(201);
    var before = typeRows();

    Response scheduled = scheduleType(target.id(), DEC);

    assertThat(scheduled.status()).as("%s", scheduled.body()).isEqualTo(201);
    assertThat(statuses(scheduled)).containsExactly("CURRENT", "PENDING");
    var entry = scheduled.data().get("entries").get(1);
    assertThat(entry.get("roomTypeId").asText()).isEqualTo(target.id().toString());
    assertThat(entry.get("capacityVersion").asInt()).isEqualTo(2);
    assertThat(entry.get("bedCapacity").asInt()).isEqualTo(3);
    assertThat(typeRows()).hasSize(2).startsWith(before.getFirst());
    assertThat(audit("ROOM_TYPE_CHANGE_SCHEDULED", room)).isEqualTo(1);
    // The room keeps its capacity until the date; an earlier date reads the earlier version.
    assertThat(read("/api/rooms/" + room).data().get("bedCapacity").asInt()).isEqualTo(4);
    var beds = capacities.read(Set.of(room), start(NOV), start(JAN)).rooms().get(room).capacity();
    assertThat(beds)
        .containsExactly(
            new RoomCapacityLock.CapacitySegment(4, start(NOV), start(DEC)),
            new RoomCapacityLock.CapacitySegment(3, start(DEC), start(JAN)));
    // The pending change protects its target (BR-RT-18, BR-RT-23).
    assertThat(post("/api/room-types/" + target.id() + "/deactivate", null).errorCode())
        .isEqualTo("ROOM_TYPE_HAS_PENDING_REASSIGNMENT");
    assertThat(
            post("/api/room-types/" + target.id() + "/capacity-versions", "{\"bedCapacity\":5}")
                .errorCode())
        .isEqualTo("ROOM_TYPE_IN_USE");
  }

  @Test
  @Tag("AC-S1-F04-009-02")
  @Tag("BR-RM-43")
  void everyOverlappingReservationFromTheDateOnMustFitTheNewType() {
    fixtures.assignment(room, "CHECKED_IN", OPENED, LocalDate.of(2027, 1, 31));
    fixtures.assignment(room, "ALLOCATED", JAN, LocalDate.of(2027, 6, 30));
    // Starts when the first one has ended; not three at one time.
    fixtures.assignment(room, "ALLOCATED", FEB, LocalDate.of(2027, 6, 30));
    // Over before the date, and released: neither counts.
    fixtures.assignment(room, "CHECKED_OUT", OPENED, LocalDate.of(2027, 6, 30));
    fixtures.assignment(room, "CANCELLED", JAN, LocalDate.of(2027, 6, 30));
    assertThat(read(typePath(room)).data().get("reservedBeds").asInt()).isEqualTo(2);

    UUID third = fixtures.assignment(room, "ALLOCATED", MAR, LocalDate.of(2027, 6, 30));
    Response refused = scheduleType(target.id(), DEC);
    assertThat(refused.status()).isEqualTo(409);
    assertThat(refused.errorCode()).isEqualTo("ROOM_CAPACITY_EXCEEDED");
    assertThat(typeRows()).hasSize(1);

    jdbc.update("DELETE FROM room_assignment WHERE id = ?", third);
    assertThat(scheduleType(target.id(), DEC).status()).isEqualTo(201);
  }

  @Test
  @Tag("AC-S1-F04-009-02")
  @Tag("BR-RM-53")
  void aTargetMustExistAndBeActiveAndLeavingAnInactiveTypeIsAllowed() {
    Response unknown = scheduleType(UUID.randomUUID(), DEC);
    assertThat(unknown.status()).isEqualTo(400);
    assertThat(unknown.detailCodes()).containsExactly("REFERENCE_NOT_FOUND");
    assertThat(read(typePath(UUID.randomUUID())).status()).isEqualTo(404);

    assertThat(post("/api/room-types/" + target.id() + "/deactivate", null).status())
        .isEqualTo(200);
    assertThat(scheduleType(target.id(), DEC).errorCode()).isEqualTo("ROOM_TYPE_INACTIVE");
    assertThat(post("/api/room-types/" + target.id() + "/reactivate", null).status())
        .isEqualTo(200);

    assertThat(post("/api/room-types/" + type.id() + "/deactivate", null).status()).isEqualTo(200);
    assertThat(scheduleType(target.id(), DEC).status()).isEqualTo(201);
    // Until the date the room still has its Inactive type, so it takes no new allocation.
    var now = capacities.read(Set.of(room), start(NOV), start(JAN)).rooms().get(room).types();
    assertThat(now).extracting(t -> t.status()).containsExactly("INACTIVE", "ACTIVE");
    assertThat(now.getLast().from()).isEqualTo(start(DEC));
  }

  @Test
  @Tag("AC-S1-F04-009-02")
  @Tag("AC-S1-F04-009-05")
  @Tag("BR-RM-44")
  @Tag("BR-RM-45")
  @Tag("BR-RM-46")
  @Tag("BR-RM-55")
  void aTypeChangeWaitsUntilAfterTheLatestBilledMonthOfTheRoomEvenAtTheSameRent() {
    jdbc.update(
        "UPDATE room_type_rent_price SET monthly_rent = 500000 WHERE room_type_id IN (?, ?)",
        type.id(),
        target.id());
    finance.issue(fixtures.student(), JAN, room, type.id());
    finance.issue(fixtures.student(), MAR, room, type.id());
    var ledger = finance.counts();

    Response shown = read(typePath(room));
    assertThat(shown.data().get("nextEffectiveFrom").asText()).isEqualTo("2027-04-01");
    assertThat(shown.data().get("latestBilledMonth").asText()).isEqualTo("2027-03");
    assertThat(scheduleType(target.id(), FEB).errorCode()).isEqualTo("EFFECTIVE_DATE_CHANGED");

    assertThat(scheduleType(target.id(), APR).status()).isEqualTo(201);
    assertThat(typeRows().getLast()).containsEntry("day", "2027-04-01");
    assertThat(finance.counts()).isEqualTo(ledger);
  }

  @Test
  @Tag("AC-S1-F04-009-02")
  @Tag("AC-S1-F04-009-07")
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RM-54")
  void aPendingTypeChangeRefusesEveryOtherAndCannotBeUndone() {
    assertThat(scheduleType(type.id(), DEC).status()).as("the current type").isEqualTo(200);
    assertThat(typeRows()).hasSize(1);
    assertThat(scheduleType(target.id(), DEC).status()).isEqualTo(201);

    for (UUID other : List.of(fixtures.roomType(6, OPENED).id(), target.id(), type.id())) {
      Response refused = scheduleType(other, JAN);
      assertThat(refused.status()).isEqualTo(409);
      assertThat(refused.errorCode()).isEqualTo("ROOM_TYPE_CHANGE_PENDING");
    }
    for (HttpMethod method : List.of(HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE)) {
      assertThat(asManager(method, typePath(room), "{}").status()).isEqualTo(405);
    }
    assertThat(typeRows()).hasSize(2);
  }

  @Test
  @Tag("AC-S1-F04-009-07")
  @Tag("BR-RT-17")
  @Tag("BR-RM-54")
  void anotherChangeIsPossibleOnceTheScheduledOneIsInForce() {
    jdbc.update(
        "INSERT INTO room_type_rent_price (id, room_type_id, monthly_rent, effective_from,"
            + " created_at) VALUES (gen_random_uuid(), ?, 777000, DATE '2026-11-01', now())",
        type.id());
    fixtures.association(room, target, NOV);

    assertThat(statuses(read(rentPath(type.id())))).containsExactly("PAST", "CURRENT");
    assertThat(statuses(read(typePath(room)))).containsExactly("PAST", "CURRENT");
    assertThat(scheduleRent(888000, DEC).status()).isEqualTo(201);
    assertThat(scheduleType(type.id(), DEC).status()).isEqualTo(201);
  }
}
