package vn.edu.hust.dmhust.modules.identity.infrastructure.web;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import vn.edu.hust.dmhust.platform.web.ApiError;
import vn.edu.hust.dmhust.platform.web.ApiErrorResponse;

/**
 * Maps {@link IdentityException} to the S1-F01 error envelope with its SD-06 status, before the
 * platform's catch-all handler sees it. {@code RATE_LIMITED} carries {@code Retry-After}.
 */
// TRACE: US-S1-F02-011 AC-S1-F02-011-02
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class IdentityExceptionHandler {

  @ExceptionHandler(IdentityException.class)
  ResponseEntity<ApiErrorResponse> identity(IdentityException e) {
    IdentityErrorCode code = e.code();
    ResponseEntity.BodyBuilder response =
        ResponseEntity.status(code.status()).contentType(MediaType.APPLICATION_JSON);
    if (e.retryAfter() != null) {
      response.header(
          HttpHeaders.RETRY_AFTER, Long.toString(Math.max(1, e.retryAfter().toSeconds())));
    }
    return response.body(
        ApiErrorResponse.of(new ApiError(code.name(), code.message(), e.details())));
  }
}
