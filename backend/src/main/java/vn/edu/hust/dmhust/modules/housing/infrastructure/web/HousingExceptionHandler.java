package vn.edu.hust.dmhust.modules.housing.infrastructure.web;

import java.util.List;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import vn.edu.hust.dmhust.modules.housing.domain.HousingError;
import vn.edu.hust.dmhust.modules.housing.domain.HousingRuleException;
import vn.edu.hust.dmhust.platform.web.ApiError;
import vn.edu.hust.dmhust.platform.web.ApiErrorResponse;

/**
 * Answers a {@link HousingRuleException} from a housing route in the platform envelope
 * (contracts/housing-api.md §Error codes): 404 {@code NOT_FOUND}; 409 with the housing code; or 400
 * {@code VALIDATION_FAILED} with one detail naming the field. It runs before the platform's
 * catch-all handler, and only for housing controllers.
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackageClasses = HousingExceptionHandler.class)
public class HousingExceptionHandler {

  @ExceptionHandler(HousingRuleException.class)
  ResponseEntity<ApiErrorResponse> rule(HousingRuleException ex) {
    HousingError error = ex.error();
    return switch (error.kind()) {
      case NOT_FOUND -> envelope(HttpStatus.NOT_FOUND, ApiError.of("NOT_FOUND", error.message()));
      case CONFLICT -> envelope(HttpStatus.CONFLICT, ApiError.of(error.name(), ex.getMessage()));
      case DETAIL ->
          envelope(
              HttpStatus.BAD_REQUEST,
              new ApiError(
                  "VALIDATION_FAILED",
                  "The request is invalid.",
                  List.of(new ApiError.FieldError(ex.field(), error.name(), ex.getMessage()))));
    };
  }

  private static ResponseEntity<ApiErrorResponse> envelope(HttpStatus status, ApiError error) {
    return ResponseEntity.status(status)
        .contentType(MediaType.APPLICATION_JSON)
        .body(ApiErrorResponse.of(error));
  }
}
