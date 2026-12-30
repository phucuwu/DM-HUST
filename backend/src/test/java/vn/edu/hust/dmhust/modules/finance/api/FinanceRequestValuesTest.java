package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ErrorKind;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/** The identifier check the Finance controllers used to repeat, with its unchanged error. */
class FinanceRequestValuesTest {

  @Test
  @Tag("AC-S3-F19-003-03")
  void aCanonicalUuidInEitherCaseIsAccepted() {
    var id = UUID.fromString("0f8fad5b-d9cb-469f-a165-70867728950e");

    assertThat(FinanceRequestValues.uuid("0f8fad5b-d9cb-469f-a165-70867728950e", "tariffId"))
        .isEqualTo(id);
    assertThat(FinanceRequestValues.uuid("0F8FAD5B-D9CB-469F-A165-70867728950E", "tariffId"))
        .isEqualTo(id);
  }

  @Test
  @Tag("AC-S3-F19-003-03")
  void aMalformedOrMissingIdentifierIsTheSameValidationErrorAsBefore() {
    for (String bad :
        new String[] {
          null,
          "",
          "not-a-uuid",
          "0f8fad5bd9cb469fa16570867728950e",
          "{0f8fad5b-d9cb-469f-a165-70867728950e}",
          "0f8fad5b-d9cb-469f-a165-70867728950e ",
          "1-2-3-4-5"
        }) {
      DomainException error =
          catchThrowableOfType(
              DomainException.class, () -> FinanceRequestValues.uuid(bad, "tariffId"));

      assertThat(error).as("input %s", bad).isNotNull();
      assertThat(error.kind()).isEqualTo(ErrorKind.VALIDATION_FAILED);
      assertThat(error.details())
          .containsExactly(new ValidationError("tariffId", "INVALID", "Invalid tariffId."));
    }
  }
}
