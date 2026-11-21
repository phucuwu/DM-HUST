package vn.edu.hust.dmhust.modules.student.infrastructure.web;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import vn.edu.hust.dmhust.modules.student.application.StudentForbiddenException;
import vn.edu.hust.dmhust.platform.web.ApiErrorResponse;

/** Maps the student module's own 403 codes to the error envelope, before the platform handler. */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class StudentExceptionHandler {

  @ExceptionHandler(StudentForbiddenException.class)
  ResponseEntity<ApiErrorResponse> forbidden(StudentForbiddenException e) {
    return ResponseEntity.status(HttpStatus.FORBIDDEN)
        .contentType(MediaType.APPLICATION_JSON)
        .body(ApiErrorResponse.of(e.code(), e.getMessage()));
  }
}
