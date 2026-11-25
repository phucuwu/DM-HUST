package vn.edu.hust.dmhust.modules.housing.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.platform.error.DomainException;

/** T031: room-type creation without a database. */
class RoomTypeTest {

  private static final LocalDate TODAY = LocalDate.of(2026, 11, 21);

  private static RoomType.Created create(String name, Integer capacity, Long rent) {
    return RoomType.create(
        UUID.randomUUID(), name, null, capacity, rent, UUID.randomUUID(), UUID.randomUUID(), TODAY);
  }

  private static String errorOf(Runnable action) {
    try {
      action.run();
    } catch (DomainException e) {
      return e.details().isEmpty() ? e.code() : e.details().getFirst().code();
    }
    throw new AssertionError("expected a DomainException");
  }

  @Test
  @Tag("AC-S1-F04-002-01")
  @Tag("BR-RT-02")
  @Tag("BR-RT-05")
  @Tag("BR-RT-07")
  @Tag("BR-RT-11")
  @Tag("BR-RT-19")
  @Tag("BR-RT-21")
  @Tag("BR-RT-26")
  void creationYieldsAnActiveTypeVersionOneAndAnInitialRentAsSeparateRecords() {
    RoomType.Created created = create(" Standard ", 4, 1_000_000L);

    assertThat(created.type().name()).isEqualTo("Standard");
    assertThat(created.type().status()).isEqualTo(RecordStatus.ACTIVE);
    assertThat(created.capacity().versionNumber()).isEqualTo(1);
    assertThat(created.capacity().bedCapacity()).isEqualTo(4);
    assertThat(created.capacity().roomTypeId()).isEqualTo(created.type().id());
    assertThat(created.rent().monthlyRent()).isEqualTo(1_000_000L);
    assertThat(created.rent().effectiveFrom()).isEqualTo(TODAY);
    assertThat(created.rent().roomTypeId()).isEqualTo(created.type().id());
    assertThat(created.capacity().id()).isNotEqualTo(created.rent().id());
  }

  @Test
  @Tag("AC-S1-F04-002-03")
  @Tag("BR-RT-02")
  @Tag("BR-RT-11")
  @Tag("BR-RT-26")
  void creationNeedsANameAndPositiveCapacityAndRent() {
    assertThat(errorOf(() -> create(" ", 4, 1L))).isEqualTo(HousingError.INVALID.name());
    assertThat(errorOf(() -> create(null, 4, 1L))).isEqualTo(HousingError.INVALID.name());
    assertThat(errorOf(() -> create("T", 0, 1L))).isEqualTo(HousingError.INVALID.name());
    assertThat(errorOf(() -> create("T", -1, 1L))).isEqualTo(HousingError.INVALID.name());
    assertThat(errorOf(() -> create("T", null, 1L))).isEqualTo(HousingError.INVALID.name());
    assertThat(errorOf(() -> create("T", 4, 0L))).isEqualTo(HousingError.INVALID.name());
    assertThat(errorOf(() -> create("T", 4, -1L))).isEqualTo(HousingError.INVALID.name());
    assertThat(errorOf(() -> create("T", 4, null))).isEqualTo(HousingError.INVALID.name());
  }

  @Test
  @Tag("AC-S1-F04-002-05")
  void theNameIsTrimmedAndAtMost200Characters() {
    assertThat(create("n".repeat(200), 1, 1L).type().name()).hasSize(200);
    assertThat(create("  " + "n".repeat(200) + " ", 1, 1L).type().name()).hasSize(200);
    assertThat(errorOf(() -> create("n".repeat(201), 1, 1L)))
        .isEqualTo(HousingError.INVALID.name());
  }
}
