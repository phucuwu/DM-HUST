package vn.edu.hust.dmhust.modules.housing.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock.CapacitySegment;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock.RoomFacts;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures.Type;
import vn.edu.hust.dmhust.support.LockHolder;
import vn.edu.hust.dmhust.support.PostgresIT;

/** S2-F14 T056: contract C-06, room locks and capacity facts, on PostgreSQL. */
class RoomCapacityLockIT extends PostgresIT {

  private static final LocalDate SINCE = LocalDate.of(2026, 1, 1);
  private static final Instant FROM = Instant.parse("2027-01-31T17:00:00Z"); // 1 February
  private static final Instant UNTIL = Instant.parse("2027-06-30T17:00:00Z"); // after 30 June
  private static final Instant MAY_1 = Instant.parse("2027-04-30T17:00:00Z");

  @Autowired private RoomCapacityLock capacity;
  @Autowired private JdbcTemplate jdbc;
  @Autowired private PlatformTransactionManager transactions;

  private HousingFixtures housing;
  private UUID building;
  private Type two;
  private UUID room;

  @BeforeEach
  void setUp() {
    housing = new HousingFixtures(jdbc);
    building = housing.building(10);
    two = housing.roomType(2, SINCE);
    room = housing.room(building, "3", two, SINCE);
  }

  private RoomFacts lock(UUID id) {
    return locked(Set.of(id)).get(id);
  }

  private Map<UUID, RoomFacts> locked(Set<UUID> ids) {
    return new TransactionTemplate(transactions)
        .execute(s -> capacity.lock(ids, FROM, UNTIL).rooms());
  }

  private Object whileHolding(Runnable holder, Callable<Object> waiter, Runnable meanwhile)
      throws Exception {
    return LockHolder.whileHolding(jdbc, transactions, holder, waiter, meanwhile);
  }

  @Test
  @Tag("AC-S2-F14-001-07")
  @Tag("BR-RT-11")
  void theFactsFollowEveryTypeOfTheInterval() {
    Type one = housing.roomType(HousingFixtures.unique("T"), 1, 1_000_000L, "INACTIVE", SINCE);
    housing.association(room, one, LocalDate.of(2027, 5, 1));
    housing.association(room, two, LocalDate.of(2027, 7, 1)); // after the interval

    RoomFacts facts = lock(room);

    assertThat(facts.buildingId()).isEqualTo(building);
    assertThat(facts.status()).isEqualTo("AVAILABLE");
    assertThat(facts.capacity())
        .containsExactly(new CapacitySegment(2, FROM, MAY_1), new CapacitySegment(1, MAY_1, UNTIL));
    assertThat(facts.types())
        .extracting(RoomCapacityLock.TypeSegment::roomTypeId, s -> s.status())
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(two.id(), "ACTIVE"),
            org.assertj.core.groups.Tuple.tuple(one.id(), "INACTIVE"));
    assertThat(capacity.read(Set.of(room), FROM, UNTIL).rooms()).containsEntry(room, facts);
  }

  @Test
  @Tag("AC-S2-F14-001-07")
  void aRoomWithoutATypeYetHasAGapAndAnUnknownRoomIsAbsent() {
    UUID later = housing.room(building, "3", two, LocalDate.of(2027, 5, 1));
    UUID unknown = UUID.randomUUID();

    var rooms = locked(Set.of(later, unknown));

    assertThat(rooms).containsOnlyKeys(later);
    assertThat(rooms.get(later).capacity()).containsExactly(new CapacitySegment(2, MAY_1, UNTIL));
  }

  @Test
  void aLockNeedsATransactionAndAForwardInterval() {
    assertThatThrownBy(() -> capacity.lock(Set.of(room), FROM, UNTIL))
        .isInstanceOf(IllegalTransactionStateException.class);
    assertThatThrownBy(() -> capacity.read(Set.of(room), FROM, FROM))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @Tag("AC-S2-F14-001-08")
  void theBuildingIsLockedBeforeTheTypeAndTheTypeBeforeTheRoom() throws Exception {
    Object answer =
        whileHolding(
            () -> forUpdate("room_type", two.id()),
            () -> lock(room),
            () -> {
              assertThat(free("building", building)).as("building locked").isFalse();
              assertThat(free("room", room)).as("room not locked yet").isTrue();
            });
    assertThat(answer).isInstanceOf(RoomFacts.class);

    whileHolding(
        () -> forUpdate("room", room),
        () -> lock(room),
        () -> assertThat(free("room_type", two.id())).as("type locked").isFalse());
  }

  @Test
  @Tag("AC-S2-F14-001-06")
  @Tag("BR-RM-05")
  void aStatusChangeCommittedDuringTheWaitIsSeen() throws Exception {
    Object answer =
        whileHolding(
            () -> jdbc.update("UPDATE room SET status = 'UNDER_MAINTENANCE' WHERE id = ?", room),
            () -> lock(room),
            () -> {});

    assertThat(((RoomFacts) answer).status()).isEqualTo("UNDER_MAINTENANCE");
  }

  @Test
  @Tag("AC-S2-F14-001-07")
  @Tag("BR-RT-11")
  void aCapacityRevisionCommittedDuringTheWaitIsSeen() throws Exception {
    UUID version = UUID.randomUUID();

    Object answer =
        whileHolding(
            () -> {
              forUpdate("room_type", two.id());
              jdbc.update(
                  "INSERT INTO room_type_capacity_version (id, room_type_id, version_number,"
                      + " bed_capacity, created_at) VALUES (?, ?, 2, 1, now())",
                  version,
                  two.id());
              housing.association(room, new Type(two.id(), version), LocalDate.of(2027, 5, 1));
            },
            () -> lock(room),
            () -> {});

    assertThat(((RoomFacts) answer).capacity())
        .containsExactly(new CapacitySegment(2, FROM, MAY_1), new CapacitySegment(1, MAY_1, UNTIL));
  }

  @Test
  @Tag("AC-S2-F14-001-08")
  void aNewTypeCommittedDuringTheWaitEndsTheTransaction() {
    Type other = housing.roomType(1, SINCE);

    assertThatThrownBy(() ->
            whileHolding(
                () -> {
                  forUpdate("room", room);
                  housing.association(room, other, LocalDate.of(2027, 5, 1));
                },
                () -> lock(room),
                () -> {}))
        .hasRootCauseInstanceOf(CannotAcquireLockException.class);
  }

  @Test
  @Tag("AC-S2-F14-001-08")
  void roomsOfOneBuildingAndTypeAreLockedConcurrently() throws Exception {
    UUID neighbour = housing.room(building, "3", two, SINCE);

    // The waiter waits for the first room only; the neighbour is locked and released meanwhile.
    whileHolding(
        () -> capacity.lock(Set.of(room), FROM, UNTIL),
        () -> lock(room),
        () -> assertThat(lock(neighbour)).isNotNull());
  }

  @Test
  @Tag("AC-S2-F14-001-08")
  void aHeldRoomExcludesEveryOtherRoomLockButNotAReferenceToTheRoom() {
    new TransactionTemplate(transactions)
        .executeWithoutResult(s -> {
          capacity.lock(Set.of(room), FROM, UNTIL);
          for (String mode : List.of("FOR UPDATE", "FOR NO KEY UPDATE", "FOR SHARE")) {
            assertThat(freeElsewhere(mode)).as(mode).isFalse();
          }
          // What a foreign key check takes: an invoice line of the room must not wait.
          assertThat(freeElsewhere("FOR KEY SHARE")).as("FOR KEY SHARE").isTrue();
        });
  }

  /** Whether another transaction gets the room in {@code mode} at once. */
  private boolean freeElsewhere(String mode) {
    TransactionTemplate other = new TransactionTemplate(transactions);
    other.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    return Boolean.TRUE.equals(other.execute(s -> free("room", room, mode)));
  }

  private void forUpdate(String table, UUID id) {
    List<UUID> locked =
        jdbc.queryForList("SELECT id FROM " + table + " WHERE id = ? FOR UPDATE", UUID.class, id);
    assertThat(locked).hasSize(1);
  }

  private boolean free(String table, UUID id) {
    return free(table, id, "FOR UPDATE");
  }

  private boolean free(String table, UUID id, String mode) {
    try {
      jdbc.queryForList("SELECT id FROM " + table + " WHERE id = ? " + mode + " NOWAIT", id);
      return true;
    } catch (PessimisticLockingFailureException locked) {
      return false;
    }
  }
}
