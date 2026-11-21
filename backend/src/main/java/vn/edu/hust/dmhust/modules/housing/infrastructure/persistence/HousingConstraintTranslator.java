package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import jakarta.persistence.PersistenceException;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.housing.domain.HousingError;
import vn.edu.hust.dmhust.platform.web.ConflictException;

/**
 * Turns a unique violation that passed a use case's pre-check, because two requests ran at once,
 * into the 409 the pre-check would have given (research R6). The platform would otherwise answer
 * 500. Any other integrity violation is a bug and is returned unchanged.
 */
@Component
public class HousingConstraintTranslator {

  private static final Map<String, HousingError> UNIQUE =
      Map.of(
          "uq_building_code_active", HousingError.BUILDING_CODE_TAKEN,
          "uq_room_type_name", HousingError.ROOM_TYPE_NAME_TAKEN,
          "uq_room_building_number", HousingError.ROOM_NUMBER_TAKEN);

  /**
   * The conflict for a known unique constraint, otherwise {@code violation} itself. A violation
   * raised by an explicit flush arrives untranslated, as a {@link PersistenceException}; one raised
   * at commit arrives as a {@link DataIntegrityViolationException}. Both are recognised.
   */
  public RuntimeException translate(RuntimeException violation) {
    if (!(violation instanceof DataIntegrityViolationException)
        && !(violation instanceof PersistenceException)) {
      return violation;
    }
    for (Map.Entry<String, HousingError> known : UNIQUE.entrySet()) {
      if (names(violation, known.getKey())) {
        HousingError error = known.getValue();
        return new ConflictException(error.name(), error.message());
      }
    }
    return violation;
  }

  /**
   * PostgreSQL names the constraint, quoted, in the message of a violation. The driver is a runtime
   * dependency only, so its exception type is not used (as in the student module).
   */
  private static boolean names(Throwable failure, String constraint) {
    for (Throwable t = failure; t != null; t = t.getCause()) {
      String message = t.getMessage();
      if (message != null && message.contains("\"" + constraint + "\"")) {
        return true;
      }
    }
    return false;
  }
}
