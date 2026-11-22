package vn.edu.hust.dmhust.modules.housing.infrastructure.web;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A field the BA names as forbidden on this operation: present, it gives 400 {@code
 * VALIDATION_FAILED} with a detail whose code is {@code FIELD_NOT_EDITABLE} (the platform derives
 * the code from this annotation's name), never a silent ignore (research R3 step 1; ERD v1 §12).
 * The message names the operation to use instead.
 */
@Documented
@Constraint(validatedBy = FieldNotEditable.MustBeAbsent.class)
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface FieldNotEditable {

  String message() default "Cannot be set through this operation.";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};

  /** Valid only when the field is absent (or null). */
  class MustBeAbsent implements ConstraintValidator<FieldNotEditable, Object> {
    @Override
    public boolean isValid(Object value, ConstraintValidatorContext context) {
      return value == null;
    }
  }
}
