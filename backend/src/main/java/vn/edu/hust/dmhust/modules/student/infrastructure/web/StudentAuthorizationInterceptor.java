package vn.edu.hust.dmhust.modules.student.infrastructure.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.lang.annotation.Annotation;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.student.application.authorization.RequireOperation;
import vn.edu.hust.dmhust.modules.student.application.authorization.RequireStudent;
import vn.edu.hust.dmhust.modules.student.application.error.ProfileErrors;

/**
 * Enforces student-module authorization before Spring MVC deserializes or validates request bodies
 * or query parameters.
 */
@Component
class StudentAuthorizationInterceptor implements HandlerInterceptor {

  private final IdentityQueries identity;
  private final Permissions permissions;

  StudentAuthorizationInterceptor(@Lazy IdentityQueries identity, @Lazy Permissions permissions) {
    this.identity = identity;
    this.permissions = permissions;
  }

  @Override
  public boolean preHandle(
      HttpServletRequest request, HttpServletResponse response, Object handler) {
    if (!(handler instanceof HandlerMethod method)) {
      return true;
    }
    RequireOperation operation = find(method, RequireOperation.class);
    if (operation != null) {
      permissions.require(operation.value());
    }
    if (find(method, RequireStudent.class) != null) {
      CurrentAccount account = identity.current().orElseThrow(ProfileErrors::notSignedIn);
      if (!account.isStudent()) {
        throw ProfileErrors.forbidden("Only a Student account may access this resource");
      }
    }
    return true;
  }

  private static <A extends Annotation> A find(HandlerMethod method, Class<A> type) {
    A onMethod = AnnotatedElementUtils.findMergedAnnotation(method.getMethod(), type);
    return onMethod != null
        ? onMethod
        : AnnotatedElementUtils.findMergedAnnotation(method.getBeanType(), type);
  }
}
