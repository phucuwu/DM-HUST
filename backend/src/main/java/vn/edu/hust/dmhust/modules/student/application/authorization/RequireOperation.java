package vn.edu.hust.dmhust.modules.student.application.authorization;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

/** Marks an endpoint with the required {@link Operation} checked before body deserialization. */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireOperation {
  Operation value();
}
