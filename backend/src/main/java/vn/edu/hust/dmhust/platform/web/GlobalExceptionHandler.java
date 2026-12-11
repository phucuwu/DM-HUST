package vn.edu.hust.dmhust.platform.web;

import jakarta.validation.ConstraintViolationException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.UnrecognizedPropertyException;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ErrorKind;

/**
 * The one place where exceptions become HTTP responses (research R5, contracts/platform-http.md).
 * Every answer is the error envelope with a fixed code; a message never carries exception text,
 * SQL, a stack trace or a credential. Unexpected failures are logged with their stack trace and
 * answered with a generic 500.
 *
 * <p>Spring MVC's own exceptions keep their standard status through {@link
 * ResponseEntityExceptionHandler}; only the body is replaced. A 422 from anywhere becomes 400
 * {@code VALIDATION_FAILED}, because invalid input is never 422 (AC-S1-F01-003-03).
 */
// TRACE: US-S1-F01-003 AC-S1-F01-003-02 AC-S1-F01-003-03 AC-S1-F01-003-06
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

  private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  /** The single error code for lock contention (decision L-12). */
  public static final String CONTENTION_CODE = "CONCURRENT_RETRY";

  /** The message of {@link #CONTENTION_CODE}, shared with the security filters. */
  public static final String CONTENTION_MESSAGE =
      "The record is being changed by another request. Try again.";

  private static final AuthenticationTrustResolverImpl TRUST =
      new AuthenticationTrustResolverImpl();

  // TRACE: US-S1-F02-011 AC-S1-F02-011-02
  @ExceptionHandler(DomainException.class)
  ResponseEntity<Object> domain(DomainException ex) {
    HttpStatus status =
        switch (ex.kind()) {
          case UNAUTHENTICATED -> HttpStatus.UNAUTHORIZED;
          case FORBIDDEN -> HttpStatus.FORBIDDEN;
          case NOT_FOUND -> HttpStatus.NOT_FOUND;
          case CONFLICT -> HttpStatus.CONFLICT;
          case VALIDATION_FAILED -> HttpStatus.BAD_REQUEST;
          case RATE_LIMITED -> HttpStatus.TOO_MANY_REQUESTS;
        };
    List<ApiError.FieldError> details =
        ex.details().stream()
            .map(d -> new ApiError.FieldError(d.field(), d.code(), d.message()))
            .toList();
    ResponseEntity.BodyBuilder response =
        ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON);
    if (ex.kind() == ErrorKind.RATE_LIMITED && ex.retryAfter() != null) {
      response.header(
          HttpHeaders.RETRY_AFTER, Long.toString(Math.max(1, ex.retryAfter().toSeconds())));
    }
    return response.body(ApiErrorResponse.of(new ApiError(ex.code(), ex.getMessage(), details)));
  }

  // TRACE: US-S1-F01-003 AC-S1-F01-003-02 AC-S1-F01-003-03 AC-S1-F01-003-06
  @ExceptionHandler(ConflictException.class)
  ResponseEntity<Object> conflict(ConflictException ex) {
    return envelope(HttpStatus.CONFLICT, new ApiError(ex.code(), ex.getMessage(), List.of()));
  }

  /**
   * Lock timeout, deadlock or serialization failure that survived the platform contention policy
   * (decision L-12, {@code architecture.md}): one code for every module. Nothing was written,
   * because the transaction rolled back; the client may repeat the request.
   */
  @ExceptionHandler({
    PessimisticLockingFailureException.class,
    jakarta.persistence.PessimisticLockException.class,
    jakarta.persistence.LockTimeoutException.class
  })
  ResponseEntity<Object> contention(Exception ex) {
    LOG.warn("Lock contention: {}", ex.getClass().getSimpleName());
    return envelope(
        HttpStatus.CONFLICT, new ApiError(CONTENTION_CODE, CONTENTION_MESSAGE, List.of()));
  }

  @ExceptionHandler(InvalidRequestException.class)
  ResponseEntity<Object> invalid(InvalidRequestException ex) {
    return validationFailed(ex.details());
  }

  @ExceptionHandler(ConstraintViolationException.class)
  ResponseEntity<Object> constraintViolation(ConstraintViolationException ex) {
    List<ApiError.FieldError> details = new ArrayList<>();
    ex.getConstraintViolations()
        .forEach(v -> {
          String path = v.getPropertyPath().toString();
          String field = path.substring(path.lastIndexOf('.') + 1);
          String code =
              v.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName();
          details.add(new ApiError.FieldError(field, toCode(code), v.getMessage()));
        });
    return validationFailed(details);
  }

  /** A permission check failed inside a handler: 401 for an anonymous caller, 403 otherwise. */
  @ExceptionHandler(AccessDeniedException.class)
  ResponseEntity<Object> accessDenied(AccessDeniedException ex) {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    boolean anonymous = auth == null || TRUST.isAnonymous(auth) || !auth.isAuthenticated();
    return anonymous ? standard(HttpStatus.UNAUTHORIZED) : standard(HttpStatus.FORBIDDEN);
  }

  @ExceptionHandler(AuthenticationException.class)
  ResponseEntity<Object> authentication(AuthenticationException ex) {
    return standard(HttpStatus.UNAUTHORIZED);
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<Object> unexpected(Exception ex, WebRequest request) {
    LOG.error("Unhandled exception on {}", request.getDescription(false), ex);
    return standard(HttpStatus.INTERNAL_SERVER_ERROR);
  }

  @Override
  protected ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    List<ApiError.FieldError> details = new ArrayList<>();
    for (FieldError error : ex.getBindingResult().getFieldErrors()) {
      details.add(
          new ApiError.FieldError(
              error.getField(), toCode(error.getCode()), error.getDefaultMessage()));
    }
    for (ObjectError error : ex.getBindingResult().getGlobalErrors()) {
      details.add(
          new ApiError.FieldError(
              error.getObjectName(), toCode(error.getCode()), error.getDefaultMessage()));
    }
    return validationFailed(details);
  }

  @Override
  protected ResponseEntity<Object> handleHandlerMethodValidationException(
      HandlerMethodValidationException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    // A controller that breaks its own return-value constraint is a server bug, not bad input.
    if (ex.isForReturnValue()) {
      LOG.error(
          "Controller return-value validation failed on {}", request.getDescription(false), ex);
      return standard(HttpStatus.INTERNAL_SERVER_ERROR);
    }
    List<ApiError.FieldError> details = new ArrayList<>();
    ex.getParameterValidationResults()
        .forEach(result -> {
          String parameter = result.getMethodParameter().getParameterName();
          for (MessageSourceResolvable error : result.getResolvableErrors()) {
            String field =
                error instanceof FieldError fieldError ? fieldError.getField() : parameter;
            String[] codes = error.getCodes();
            String code = codes == null || codes.length == 0 ? null : codes[codes.length - 1];
            details.add(new ApiError.FieldError(field, toCode(code), error.getDefaultMessage()));
          }
        });
    return validationFailed(details);
  }

  @Override
  protected ResponseEntity<Object> handleTypeMismatch(
      TypeMismatchException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
    String field =
        ex instanceof MethodArgumentTypeMismatchException m ? m.getName() : ex.getPropertyName();
    return validationFailed(
        List.of(new ApiError.FieldError(field, "TYPE_MISMATCH", "Has the wrong type.")));
  }

  /**
   * A body field the request type does not declare is 400 {@code VALIDATION_FAILED} naming it
   * ({@code spring.jackson.deserialization.fail-on-unknown-properties}; S1-F04 decision D-3). Every
   * other unreadable body keeps the standard answer, without parser text.
   */
  // TRACE: US-S1-F04-006 AC-S1-F04-006-04 BR-RM-39
  @Override
  // TRACE: US-S1-F02-010 AC-S1-F02-010-04
  protected ResponseEntity<Object> handleHttpMessageNotReadable(
      HttpMessageNotReadableException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    if (ex.getCause() instanceof UnrecognizedPropertyException unknown) {
      return validationFailed(
          List.of(
              new ApiError.FieldError(
                  fieldPath(unknown), "UNKNOWN_FIELD", "Is not a field of this request.")));
    }
    return super.handleHttpMessageNotReadable(ex, headers, status, request);
  }

  /** {@code bed_capacity}, or {@code items[0].bed_capacity} inside a nested body. */
  private static String fieldPath(UnrecognizedPropertyException unknown) {
    StringBuilder path = new StringBuilder();
    for (JacksonException.Reference reference : unknown.getPath()) {
      if (reference.getPropertyName() != null) {
        if (!path.isEmpty()) {
          path.append('.');
        }
        path.append(reference.getPropertyName());
      } else if (reference.getIndex() >= 0) {
        path.append('[').append(reference.getIndex()).append(']');
      }
    }
    return path.isEmpty() ? unknown.getPropertyName() : path.toString();
  }

  @Override
  protected ResponseEntity<Object> handleMissingServletRequestParameter(
      MissingServletRequestParameterException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    return validationFailed(
        List.of(new ApiError.FieldError(ex.getParameterName(), "REQUIRED", "Is required.")));
  }

  /**
   * Every other Spring MVC exception: its standard status and headers (such as {@code Allow} for
   * 405), with the envelope as body.
   */
  @Override
  protected ResponseEntity<Object> handleExceptionInternal(
      Exception ex,
      @Nullable Object body,
      HttpHeaders headers,
      HttpStatusCode statusCode,
      WebRequest request) {
    HttpStatusCode status =
        statusCode.value() == HttpStatus.UNPROCESSABLE_CONTENT.value()
            ? HttpStatus.BAD_REQUEST
            : statusCode;
    if (status.is5xxServerError()) {
      LOG.error("Request failed on {}", request.getDescription(false), ex);
    }
    HttpHeaders out = new HttpHeaders();
    out.putAll(headers);
    out.setContentType(MediaType.APPLICATION_JSON);
    return ResponseEntity.status(status)
        .headers(out)
        .body(ApiErrorResponse.of(standardError(status)));
  }

  private static ResponseEntity<Object> validationFailed(List<ApiError.FieldError> details) {
    return envelope(
        HttpStatus.BAD_REQUEST,
        new ApiError("VALIDATION_FAILED", "The request is invalid.", details));
  }

  private static ResponseEntity<Object> standard(HttpStatus status) {
    return envelope(status, standardError(status));
  }

  private static ResponseEntity<Object> envelope(HttpStatusCode status, ApiError error) {
    return ResponseEntity.status(status)
        .contentType(MediaType.APPLICATION_JSON)
        .body(ApiErrorResponse.of(error));
  }

  /** The fixed code and generic message for a status (contracts/platform-http.md). */
  static ApiError standardError(HttpStatusCode status) {
    int value = status.value();
    if (status.is5xxServerError()) {
      return ApiError.of("INTERNAL_ERROR", "An unexpected error occurred.");
    }
    return switch (value) {
      case 400 -> ApiError.of("VALIDATION_FAILED", "The request is invalid.");
      case 401 -> ApiError.of("AUTH_REQUIRED", "Authentication is required.");
      case 403 -> ApiError.of("FORBIDDEN", "You do not have permission to perform this action.");
      case 404 -> ApiError.of("NOT_FOUND", "The requested resource was not found.");
      case 405 -> ApiError.of("METHOD_NOT_ALLOWED", "This method is not allowed here.");
      case 415 -> ApiError.of("UNSUPPORTED_MEDIA_TYPE", "This content type is not supported.");
      case 429 -> ApiError.of("RATE_LIMITED", "Too many requests.");
      default -> {
        // A status outside the contract: its standard name, never exception text.
        HttpStatus known = HttpStatus.resolve(value);
        yield known == null
            ? ApiError.of("ERROR", "The request could not be completed.")
            : ApiError.of(known.name(), known.getReasonPhrase() + ".");
      }
    };
  }

  /** {@code NotBlank} or {@code typeMismatch} to {@code NOT_BLANK} or {@code TYPE_MISMATCH}. */
  static String toCode(@Nullable String code) {
    if (code == null || code.isBlank()) {
      return "INVALID";
    }
    return code.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toUpperCase(Locale.ROOT);
  }
}
