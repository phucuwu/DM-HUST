package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import vn.edu.hust.dmhust.platform.web.ConflictException;

/**
 * T022: a unique violation that passed the use case's pre-check (two requests at once) is a 409
 * with the module code, not the platform's 500 (research R6). Any other violation is a bug and
 * stays as it is.
 */
class HousingConstraintTranslatorTest {

  private final HousingConstraintTranslator translator = new HousingConstraintTranslator();

  private static DataIntegrityViolationException violation(String constraint) {
    return new DataIntegrityViolationException(
        "could not execute statement",
        new SQLException(
            "ERROR: duplicate key value violates unique constraint \"" + constraint + "\""));
  }

  @Test
  void theThreeUniqueConstraintsBecomeTheirConflictCodes() {
    assertThat(translator.translate(violation("uq_building_code_active")))
        .isInstanceOfSatisfying(
            ConflictException.class, c -> assertThat(c.code()).isEqualTo("BUILDING_CODE_TAKEN"));
    assertThat(translator.translate(violation("uq_room_type_name")))
        .isInstanceOfSatisfying(
            ConflictException.class, c -> assertThat(c.code()).isEqualTo("ROOM_TYPE_NAME_TAKEN"));
    assertThat(translator.translate(violation("uq_room_building_number")))
        .isInstanceOfSatisfying(
            ConflictException.class, c -> assertThat(c.code()).isEqualTo("ROOM_NUMBER_TAKEN"));
  }

  @Test
  void theConflictMessageCarriesNoSql() {
    RuntimeException translated = translator.translate(violation("uq_room_type_name"));
    assertThat(translated.getMessage()).doesNotContain("duplicate key", "uq_", "ERROR");
  }

  @Test
  void anyOtherViolationIsReturnedUnchanged() {
    DataIntegrityViolationException other = violation("ck_room_floor");
    assertThat(translator.translate(other)).isSameAs(other);
    DataIntegrityViolationException noCause = new DataIntegrityViolationException("x");
    assertThat(translator.translate(noCause)).isSameAs(noCause);
  }
}
