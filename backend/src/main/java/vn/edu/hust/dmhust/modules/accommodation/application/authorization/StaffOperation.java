package vn.edu.hust.dmhust.modules.accommodation.application.authorization;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

/**
 * The operation a staff endpoint needs. Like {@link StudentSelfService}, it is checked before the
 * request body is read, so a refused caller never gets a validation answer (http-api.md §2, order
 * of checks). The handler checks it again.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface StaffOperation {
  Operation value();
}
