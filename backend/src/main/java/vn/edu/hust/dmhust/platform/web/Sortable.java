package vn.edu.hust.dmhust.platform.web;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares, on a {@link PageQuery} parameter, the sort keys the endpoint accepts. Any other key
 * gives 400 {@code VALIDATION_FAILED}. Without this annotation no sort key is accepted.
 */
// TRACE: US-S1-F01-003 AC-S1-F01-003-04
@Documented
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface Sortable {

  /** Accepted sort keys (entity property names). */
  String[] value() default {};

  /** The unique property appended last, ascending, as tie-breaker. */
  String tieBreaker() default "id";
}
