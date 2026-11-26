package vn.edu.hust.dmhust.modules.housing.api;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.housing.api.request.PatchRequest;
import vn.edu.hust.dmhust.modules.housing.api.request.RoomTypeEditRequest;
import vn.edu.hust.dmhust.modules.housing.api.request.RoomUpdateRequest;

/**
 * Regression test: explicit {@code null} on forbidden fields of a {@link PatchRequest} must be
 * rejected with {@code FIELD_NOT_EDITABLE}, not treated as omitted.
 */
class PatchRequestValidationTest {

  private final ObjectMapper json = JsonMapper.builder().build();
  private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

  @Test
  @Tag("AC-S1-F04-003-04")
  void roomTypeEditRejectsExplicitNullBedCapacityAndMonthlyRent() {
    RoomTypeEditRequest edit =
        json.readValue(
            "{\"version\":0,\"bedCapacity\":null,\"monthlyRent\":null}", RoomTypeEditRequest.class);

    Set<ConstraintViolation<RoomTypeEditRequest>> violations = validator.validate(edit);

    assertThat(violations)
        .extracting(
            v -> v.getPropertyPath().toString(),
            v -> v.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName())
        .containsExactlyInAnyOrder(
            org.assertj.core.groups.Tuple.tuple("bedCapacity", "FieldNotEditable"),
            org.assertj.core.groups.Tuple.tuple("monthlyRent", "FieldNotEditable"));
  }

  @Test
  @Tag("AC-S1-F04-007-03")
  void roomUpdateRejectsExplicitNullStatusAndBedCapacity() {
    RoomUpdateRequest update =
        json.readValue(
            "{\"version\":0,\"status\":null,\"bedCapacity\":null}", RoomUpdateRequest.class);

    Set<ConstraintViolation<RoomUpdateRequest>> violations = validator.validate(update);

    assertThat(violations)
        .extracting(
            v -> v.getPropertyPath().toString(),
            v -> v.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName())
        .containsExactlyInAnyOrder(
            org.assertj.core.groups.Tuple.tuple("status", "FieldNotEditable"),
            org.assertj.core.groups.Tuple.tuple("bedCapacity", "FieldNotEditable"));
  }

  @Test
  @Tag("AC-S1-F04-007-03")
  void omittedForbiddenFieldsRemainValid() {
    RoomUpdateRequest update =
        json.readValue("{\"version\":0,\"roomNumber\":\"101\"}", RoomUpdateRequest.class);

    assertThat(validator.validate(update)).isEmpty();
  }
}
