package vn.edu.hust.dmhust.modules.student.api;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import vn.edu.hust.dmhust.modules.student.application.error.ConflictException;
import vn.edu.hust.dmhust.modules.student.application.error.InvalidRequestException;
import vn.edu.hust.dmhust.modules.student.application.error.StudentForbiddenException;
import vn.edu.hust.dmhust.modules.student.application.error.StudentNotFoundException;
import vn.edu.hust.dmhust.platform.web.ApiError;
import vn.edu.hust.dmhust.platform.web.ApiErrorResponse;

/** Maps student application failures to the existing HTTP status and error envelope. */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class StudentExceptionHandler {

  @ExceptionHandler(StudentForbiddenException.class)
  ResponseEntity<ApiErrorResponse> forbidden(StudentForbiddenException e) {
    return ResponseEntity.status(HttpStatus.FORBIDDEN)
        .contentType(MediaType.APPLICATION_JSON)
        .body(ApiErrorResponse.of(e.code(), e.getMessage()));
  }

  @ExceptionHandler(ConflictException.class)
  ResponseEntity<ApiErrorResponse> conflict(ConflictException e) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .contentType(MediaType.APPLICATION_JSON)
        .body(ApiErrorResponse.of(e.code(), e.getMessage()));
  }

  @ExceptionHandler(InvalidRequestException.class)
  ResponseEntity<ApiErrorResponse> invalid(InvalidRequestException e) {
    return ResponseEntity.badRequest()
        .contentType(MediaType.APPLICATION_JSON)
        .body(
            ApiErrorResponse.of(
                new ApiError(
                    "VALIDATION_FAILED",
                    "The request is invalid.",
                    e.details().stream()
                        .map(v -> new ApiError.FieldError(v.field(), v.code(), v.message()))
                        .toList())));
  }

  @ExceptionHandler(StudentNotFoundException.class)
  ResponseEntity<ApiErrorResponse> notFound(StudentNotFoundException e) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .contentType(MediaType.APPLICATION_JSON)
        .body(ApiErrorResponse.of("NOT_FOUND", "The requested resource was not found."));
  }
}
