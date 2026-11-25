package vn.edu.hust.dmhust.modules.housing.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.edu.hust.dmhust.platform.error.DomainException;

/** T037: floor text and its bound (DEC BQ-06e, BQ-13; research R8). */
class FloorTest {

  @Test
  @Tag("AC-S1-F04-006-06")
  @Tag("BR-RM-02")
  void aWholeNumberWithinTheFloorCountIsValid() {
    Floor floor = Floor.parse("3");
    assertThat(floor.text()).isEqualTo("3");
    assertThat(floor.value()).isEqualTo(3);
    floor.requireWithin(5);
    Floor.parse(" 5 ").requireWithin(5);
  }

  @ParameterizedTest
  @ValueSource(strings = {"0", "01", "Hầm", "", " ", "-1", "2a", "1.5"})
  @Tag("AC-S1-F04-006-06")
  @Tag("BR-RM-02")
  void aMalformedFloorIsInvalid(String text) {
    assertThatThrownBy(() -> Floor.parse(text))
        .isInstanceOf(DomainException.class)
        .satisfies(e -> {
          DomainException rule = (DomainException) e;
          assertThat(rule.details()).hasSize(1);
          assertThat(rule.details().getFirst().code()).isEqualTo(HousingError.INVALID.name());
          assertThat(rule.details().getFirst().field()).isEqualTo("floor");
        });
  }

  @Test
  @Tag("AC-S1-F04-006-06")
  @Tag("BR-RM-02")
  void aFloorAboveTheFloorCountIsOutOfRangeComparedAsIntegers() {
    assertThat(errorOf("6", 5)).isEqualTo(HousingError.FLOOR_OUT_OF_RANGE.name());
    assertThat(errorOf("8", 3)).isEqualTo(HousingError.FLOOR_OUT_OF_RANGE.name());
    // As text "9" > "10"; as integers 9 < 10.
    Floor.parse("9").requireWithin(10);
    assertThat(errorOf("10", 9)).isEqualTo(HousingError.FLOOR_OUT_OF_RANGE.name());
    assertThat(errorOf("9".repeat(20), Integer.MAX_VALUE))
        .isEqualTo(HousingError.FLOOR_OUT_OF_RANGE.name());
  }

  private static String errorOf(String text, int floorCount) {
    try {
      Floor.parse(text).requireWithin(floorCount);
    } catch (DomainException e) {
      return e.details().getFirst().code();
    }
    throw new AssertionError("expected a DomainException");
  }
}
