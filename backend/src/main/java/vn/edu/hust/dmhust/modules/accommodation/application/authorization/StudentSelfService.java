package vn.edu.hust.dmhust.modules.accommodation.application.authorization;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks an endpoint that only a signed-in Student may call on their own records (S2-F14 research
 * R-13, http-api.md §3). Authorization runs before the request body is read, so a refused caller
 * never gets a validation answer (http-api.md §2, order of checks).
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface StudentSelfService {}
