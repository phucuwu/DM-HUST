package vn.edu.hust.dmhust.modules.housing.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.accommodation.support.AccommodationIT;
import vn.edu.hust.dmhust.modules.housing.contract.BuildingRoomsQuery;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery.RoomLabel;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;

/** S2-F14 T009: contract C-17, room labels for other modules. */
class RoomDirectoryQueryIT extends AccommodationIT {

  private static final LocalDate SINCE = LocalDate.of(2026, 1, 1);

  @Autowired private RoomDirectoryQuery directory;
  @Autowired private BuildingRoomsQuery buildingRooms;
  @Autowired private PlatformTransactionManager transactions;

  private HousingFixtures housing;
  private UUID building;
  private String code;

  @BeforeEach
  void setUp() {
    housing = fixtures.housing();
    code = HousingFixtures.unique("B");
    building = housing.building(code, 10, "ACTIVE");
  }

  @Test
  void labelsKnownRoomsOnly() {
    HousingFixtures.Type type = housing.roomType(4, SINCE);
    UUID r1 = housing.room(building, "3", "305", type, "AVAILABLE", SINCE);
    UUID r2 = housing.room(building, "12", "12A", type, "UNDER_MAINTENANCE", SINCE);

    Map<UUID, RoomLabel> labels = directory.labels(Set.of(r1, r2, UUID.randomUUID()));

    assertThat(labels).containsOnlyKeys(r1, r2);
    assertThat(labels.get(r1))
        .isEqualTo(new RoomLabel(r1, building, code, "3", "305", "AVAILABLE"));
    assertThat(labels.get(r2))
        .isEqualTo(new RoomLabel(r2, building, code, "12", "12A", "UNDER_MAINTENANCE"));
  }

  @Test
  @Tag("AC-S2-F14-008-01")
  void anInactiveRoomKeepsItsLabel() {
    UUID room = housing.room(building, "2", "201", housing.roomType(2, SINCE), "INACTIVE", SINCE);

    assertThat(directory.labels(Set.of(room)).get(room))
        .isEqualTo(new RoomLabel(room, building, code, "2", "201", "INACTIVE"));
  }

  @Test
  @Tag("AC-S2-F14-009-02")
  void theRoomsOfABuildingIncludeInactiveOnesAndNoOthers() {
    HousingFixtures.Type type = housing.roomType(4, SINCE);
    UUID open = housing.room(building, "3", type, SINCE);
    UUID inactive = housing.room(building, "2", "201", type, "INACTIVE", SINCE);
    housing.room(housing.building(5), "3", type, SINCE);

    assertThat(buildingRooms.roomsIn(Set.of(building))).containsExactlyInAnyOrder(open, inactive);
    assertThat(buildingRooms.roomsIn(Set.of(UUID.randomUUID()))).isEmpty();
    assertThat(buildingRooms.roomsIn(Set.of())).isEmpty();
  }

  @Test
  void anEmptySetGivesAnEmptyMap() {
    assertThat(directory.labels(Set.of())).isEmpty();
  }

  @Test
  void labelsTakeNoRowLock() {
    UUID room = housing.room(building, "3", housing.roomType(4, SINCE), SINCE);
    TransactionTemplate tx = new TransactionTemplate(transactions);
    TransactionTemplate other = new TransactionTemplate(transactions);
    other.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    tx.executeWithoutResult(status -> {
      assertThat(directory.labels(Set.of(room))).containsKey(room);
      // Another connection locks the room at once: the labels held no lock on it.
      Integer locked =
          other.execute(inner ->
              jdbc.queryForObject(
                  "SELECT 1 FROM room WHERE id = ? FOR UPDATE NOWAIT", Integer.class, room));
      assertThat(locked).isEqualTo(1);
    });
  }
}
